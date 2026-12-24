package vn.qlda.db;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.SQLIntegrityConstraintViolationException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

import vn.qlda.config.AppConfig;
import vn.qlda.exception.DataAccessException;
import vn.qlda.exception.ValidationException;

/**
 * Cổng duy nhất để làm việc với CSDL: cấp kết nối, quản lý giao dịch và khởi tạo lược đồ.
 *
 * <p>Giao dịch gắn với luồng hiện tại qua {@link ThreadLocal}, nhờ vậy nhiều DAO được gọi trong cùng một
 * {@link #inTransaction} sẽ dùng chung một kết nối mà không phải truyền kết nối qua tham số.</p>
 */
public final class Database implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(Database.class.getName());

    private final ConnectionPool pool;
    private final ThreadLocal<Connection> current = new ThreadLocal<>();

    public Database(ConnectionPool pool) {
        this.pool = pool;
    }

    public static Database open(AppConfig config) {
        ConnectionPool pool = new ConnectionPool(
                config.get("db.url", ""),
                config.get("db.user", ""),
                config.get("db.password", ""),
                config.getInt("db.pool.size", 8),
                config.getInt("db.pool.timeout.ms", 5000));
        Database database = new Database(pool);
        try {
            database.runScript("/db/schema.sql");
        } catch (RuntimeException e) {
            pool.close();
            throw e;
        }
        return database;
    }

    /** Chạy một truy vấn bằng kết nối của giao dịch hiện tại, hoặc một kết nối mượn tạm. */
    public <T> T withConnection(SqlWork<T> work) {
        Connection shared = current.get();
        try {
            if (shared != null) {
                return work.execute(shared);
            }
            try (Connection connection = pool.borrow()) {
                return work.execute(connection);
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    /**
     * Chạy {@code work} trong một giao dịch: hoặc mọi thay đổi cùng được lưu, hoặc không thay đổi nào.
     * Lời gọi lồng nhau tham gia vào giao dịch bên ngoài.
     */
    public <T> T inTransaction(Supplier<T> work) {
        return runTransaction(work, null);
    }

    /**
     * Giao dịch đọc nhất quán: mọi truy vấn bên trong nhìn thấy cùng một thời điểm dữ liệu, dù người khác
     * đang ghi. Dùng khi sao lưu.
     */
    public <T> T inSnapshot(Supplier<T> work) {
        return runTransaction(work, Connection.TRANSACTION_REPEATABLE_READ);
    }

    private <T> T runTransaction(Supplier<T> work, Integer isolation) {
        if (current.get() != null) {
            return work.get();
        }
        try (Connection connection = pool.borrow()) {
            Integer previousIsolation = null;
            if (isolation != null) {
                previousIsolation = connection.getTransactionIsolation();
                connection.setTransactionIsolation(isolation);
            }
            connection.setAutoCommit(false);
            current.set(connection);
            try {
                T result = work.get();
                connection.commit();
                return result;
            } catch (RuntimeException | Error e) {
                rollback(connection, e);
                throw e;
            } finally {
                current.remove();
                restoreIsolation(connection, previousIsolation);
            }
        } catch (SQLException e) {
            throw translate(e);
        }
    }

    /** Kết nối hỏng thì bể sẽ tự loại bỏ khi nhận lại, nên ở đây chỉ cần ghi nhật ký. */
    private static void restoreIsolation(Connection connection, Integer isolation) {
        if (isolation == null) {
            return;
        }
        try {
            connection.setTransactionIsolation(isolation);
        } catch (SQLException e) {
            LOG.log(Level.WARNING, "Không trả lại được mức cô lập giao dịch", e);
        }
    }

    public void inTransaction(Runnable work) {
        inTransaction(() -> {
            work.run();
            return null;
        });
    }

    private static void rollback(Connection connection, Throwable original) {
        try {
            connection.rollback();
        } catch (SQLException e) {
            original.addSuppressed(e);
        }
    }

    private static RuntimeException translate(SQLException e) {
        String state = e.getSQLState();
        boolean constraint = e instanceof SQLIntegrityConstraintViolationException
                || (state != null && state.startsWith("23"));
        if (constraint) {
            return new ValidationException(
                    "Thao tác bị từ chối vì trùng dữ liệu hoặc bản ghi đang được dùng ở nơi khác.", e);
        }
        return new DataAccessException("Không truy cập được cơ sở dữ liệu: " + e.getMessage(), e);
    }

    private void runScript(String resource) {
        List<String> statements = readStatements(resource);
        withConnection(connection -> {
            try (Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
            }
            return null;
        });
    }

    private static List<String> readStatements(String resource) {
        List<String> statements = new ArrayList<>();
        try (InputStream in = Database.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IOException("Thiếu tài nguyên " + resource);
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
            StringBuilder sql = new StringBuilder();
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("--")) {
                    continue;
                }
                sql.append(trimmed).append(' ');
                if (trimmed.endsWith(";")) {
                    sql.setLength(sql.length() - 2);
                    statements.add(sql.toString());
                    sql.setLength(0);
                }
            }
        } catch (IOException e) {
            throw new DataAccessException("Không đọc được tệp lược đồ " + resource, e);
        }
        return statements;
    }

    public ConnectionPool.Stats poolStats() {
        return pool.stats();
    }

    @Override
    public void close() {
        pool.close();
    }
}
