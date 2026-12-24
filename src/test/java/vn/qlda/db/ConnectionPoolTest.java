package vn.qlda.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.SQLTimeoutException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

@Timeout(30)
class ConnectionPoolTest {

    private final ConnectionPool pool =
            new ConnectionPool("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1", "sa", "", 3, 300);

    @AfterEach
    void close() {
        pool.close();
    }

    @Test
    @DisplayName("Bể cạn thì chờ có thời hạn rồi báo lỗi, không treo")
    void timesOutWhenExhausted() throws SQLException {
        try (Connection a = pool.borrow(); Connection b = pool.borrow(); Connection c = pool.borrow()) {
            assertEquals(3, pool.stats().inUse());
            assertThrows(SQLTimeoutException.class, pool::borrow);
        }
        assertEquals(0, pool.stats().inUse());
    }

    @Test
    @DisplayName("Luồng đang chờ được đánh thức khi có kết nối trả về")
    void wakesWaitingThread() throws Exception {
        List<Connection> held = new ArrayList<>();
        for (int i = 0; i < 3; i++) {
            held.add(pool.borrow());
        }
        ExecutorService executor = Executors.newSingleThreadExecutor();
        try {
            Future<Boolean> waiting = executor.submit(() -> {
                try (Connection connection = pool.borrow()) {
                    return !connection.isClosed();
                }
            });
            Thread.sleep(50);
            held.remove(0).close();
            assertTrue(waiting.get(2, TimeUnit.SECONDS));
        } finally {
            executor.shutdownNow();
            for (Connection connection : held) {
                connection.close();
            }
        }
    }

    @Test
    @DisplayName("40 luồng dùng chung 3 kết nối: không vượt giới hạn, không rò rỉ")
    void survivesContention() throws Exception {
        ConnectionPool shared = new ConnectionPool("jdbc:h2:mem:" + UUID.randomUUID() + ";DB_CLOSE_DELAY=-1",
                "sa", "", 3, 10_000);
        AtomicInteger inUse = new AtomicInteger();
        AtomicInteger peak = new AtomicInteger();
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(40);
        try (shared) {
            List<Future<?>> futures = new ArrayList<>();
            for (int i = 0; i < 40; i++) {
                futures.add(executor.submit(() -> {
                    start.await();
                    for (int k = 0; k < 25; k++) {
                        try (Connection connection = shared.borrow(); Statement st = connection.createStatement()) {
                            peak.accumulateAndGet(inUse.incrementAndGet(), Math::max);
                            st.execute("SELECT 1");
                            inUse.decrementAndGet();
                        }
                    }
                    return null;
                }));
            }
            start.countDown();
            for (Future<?> future : futures) {
                future.get(20, TimeUnit.SECONDS);
            }
            assertTrue(peak.get() <= 3, "số kết nối đồng thời: " + peak.get());
            assertEquals(0, shared.stats().inUse());
            assertTrue(shared.stats().total() <= 3);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    @DisplayName("Kết nối trả về giữa giao dịch dở dang được hủy thay đổi")
    void rollsBackOnReturn() throws SQLException {
        try (Connection connection = pool.borrow(); Statement st = connection.createStatement()) {
            st.execute("CREATE TABLE thu (x INT)");
            connection.setAutoCommit(false);
            st.executeUpdate("INSERT INTO thu VALUES (1)");
        }
        try (Connection connection = pool.borrow(); Statement st = connection.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM thu")) {
            rs.next();
            assertEquals(0, rs.getInt(1));
            assertTrue(connection.getAutoCommit());
        }
    }

    @Test
    @DisplayName("Không dùng được kết nối đã trả về bể; đóng hai lần vô hại")
    void returnedConnectionIsUnusable() throws SQLException {
        Connection connection = pool.borrow();
        connection.close();
        connection.close();
        assertTrue(connection.isClosed());
        assertThrows(SQLException.class, connection::createStatement);
        assertEquals(1, pool.stats().total());
        assertFalse(pool.stats().idle() > 1);
    }
}
