package vn.qlda.db;

import java.sql.Connection;
import java.sql.SQLException;

/** Một đoạn công việc cần kết nối CSDL và có thể ném {@link SQLException}. */
@FunctionalInterface
public interface SqlWork<T> {
    T execute(Connection connection) throws SQLException;
}
