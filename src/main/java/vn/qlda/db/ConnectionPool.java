package vn.qlda.db;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.SQLTimeoutException;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.Condition;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Bể kết nối JDBC an toàn với đa luồng.
 *
 * <p>Trạng thái dùng chung ({@code idle}, {@code total}, {@code closed}) chỉ được đọc và ghi khi đang
 * giữ {@code lock}. Luồng cần kết nối mà bể đã cạn sẽ ngủ trên {@link Condition} {@code available}
 * và được đánh thức khi có kết nối trả về. Có thời hạn chờ nên không bao giờ treo vô hạn. Các thao tác
 * chậm (mở, kiểm tra, đóng kết nối thật) đều nằm ngoài vùng khóa.</p>
 */
public final class ConnectionPool implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(ConnectionPool.class.getName());
    private static final int VALIDATION_SECONDS = 2;

    private final String url;
    private final String user;
    private final String password;
    private final int maxSize;
    private final long timeoutMillis;

    private final ReentrantLock lock = new ReentrantLock(true);
    private final Condition available = lock.newCondition();
    private final Deque<Connection> idle = new ArrayDeque<>();
    private int total;
    private boolean closed;

    public ConnectionPool(String url, String user, String password, int maxSize, long timeoutMillis) {
        if (maxSize < 1) {
            throw new IllegalArgumentException("maxSize phải lớn hơn 0");
        }
        this.url = url;
        this.user = user;
        this.password = password;
        this.maxSize = maxSize;
        this.timeoutMillis = timeoutMillis;
    }

    /**
     * Mượn một kết nối. Nơi gọi phải đóng kết nối (try-with-resources); lệnh {@code close()} khi đó
     * trả kết nối về bể chứ không ngắt kết nối thật.
     */
    public Connection borrow() throws SQLException {
        long remaining = TimeUnit.MILLISECONDS.toNanos(timeoutMillis);
        while (true) {
            Connection candidate = null;
            lock.lock();
            try {
                while (idle.isEmpty() && total >= maxSize && !closed) {
                    if (remaining <= 0) {
                        throw new SQLTimeoutException("Hết thời gian chờ kết nối CSDL (" + timeoutMillis + " ms)");
                    }
                    remaining = available.awaitNanos(remaining);
                }
                if (closed) {
                    throw new SQLException("Bể kết nối đã đóng");
                }
                if (idle.isEmpty()) {
                    total++; // giữ chỗ trước, mở kết nối thật sau khi đã nhả khóa
                } else {
                    candidate = idle.pop();
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new SQLException("Luồng bị ngắt khi đang chờ kết nối", e);
            } finally {
                lock.unlock();
            }

            if (candidate == null) {
                return wrap(openReserved());
            }
            if (isUsable(candidate)) {
                return wrap(candidate);
            }
            closeQuietly(candidate);
            releaseSlot();
        }
    }

    private Connection openReserved() throws SQLException {
        try {
            return DriverManager.getConnection(url, user, password);
        } catch (SQLException e) {
            releaseSlot();
            throw e;
        }
    }

    private void releaseSlot() {
        lock.lock();
        try {
            total--;
            available.signal();
        } finally {
            lock.unlock();
        }
    }

    private static boolean isUsable(Connection connection) {
        try {
            return connection.isValid(VALIDATION_SECONDS);
        } catch (SQLException e) {
            return false;
        }
    }

    /** Đưa kết nối về trạng thái sạch rồi trả lại bể. */
    private void giveBack(Connection connection) {
        boolean reusable = resetState(connection);
        boolean mustClose = false;
        lock.lock();
        try {
            if (closed || !reusable) {
                total--;
                mustClose = true;
            } else {
                idle.push(connection);
            }
            available.signal();
        } finally {
            lock.unlock();
        }
        if (mustClose) {
            closeQuietly(connection);
        }
    }

    private static boolean resetState(Connection connection) {
        try {
            if (!connection.getAutoCommit()) {
                connection.rollback();
                connection.setAutoCommit(true);
            }
            return true;
        } catch (SQLException e) {
            LOG.log(Level.FINE, "Loại bỏ kết nối hỏng", e);
            return false;
        }
    }

    /** Bọc kết nối thật bằng proxy động để {@code close()} mang nghĩa "trả về bể". */
    private Connection wrap(Connection target) {
        AtomicBoolean returned = new AtomicBoolean();
        return (Connection) Proxy.newProxyInstance(Connection.class.getClassLoader(),
                new Class<?>[]{Connection.class}, (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "close" -> {
                            if (returned.compareAndSet(false, true)) {
                                giveBack(target);
                            }
                            return null;
                        }
                        case "isClosed" -> {
                            return returned.get() || target.isClosed();
                        }
                        default -> {
                            if (returned.get()) {
                                throw new SQLException("Kết nối đã được trả về bể");
                            }
                            try {
                                return method.invoke(target, args);
                            } catch (InvocationTargetException e) {
                                throw e.getCause();
                            }
                        }
                    }
                });
    }

    public Stats stats() {
        lock.lock();
        try {
            return new Stats(total, idle.size(), maxSize);
        } finally {
            lock.unlock();
        }
    }

    @Override
    public void close() {
        Deque<Connection> toClose;
        lock.lock();
        try {
            if (closed) {
                return;
            }
            closed = true;
            toClose = new ArrayDeque<>(idle);
            total -= idle.size();
            idle.clear();
            available.signalAll();
        } finally {
            lock.unlock();
        }
        toClose.forEach(ConnectionPool::closeQuietly);
    }

    private static void closeQuietly(Connection connection) {
        try {
            connection.close();
        } catch (SQLException e) {
            LOG.log(Level.FINE, "Lỗi khi đóng kết nối", e);
        }
    }

    /** Số liệu tức thời của bể kết nối. */
    public record Stats(int total, int idle, int max) {
        public int inUse() {
            return total - idle;
        }
    }
}
