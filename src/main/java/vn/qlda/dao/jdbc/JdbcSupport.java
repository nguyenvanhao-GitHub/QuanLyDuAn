package vn.qlda.dao.jdbc;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import vn.qlda.db.Database;

/**
 * Phần dùng chung của mọi DAO: chuẩn bị câu lệnh, gán tham số, đọc kết quả, đóng tài nguyên.
 *
 * <p>Toàn bộ giá trị đều đi qua {@link PreparedStatement}; không nơi nào nối chuỗi dữ liệu người dùng
 * vào câu SQL, nên không có chỗ cho SQL Injection.</p>
 */
abstract class JdbcSupport {

    protected final Database database;

    protected JdbcSupport(Database database) {
        this.database = database;
    }

    /** Chuyển một dòng kết quả thành đối tượng. */
    @FunctionalInterface
    protected interface RowMapper<R> {
        R map(ResultSet rs) throws SQLException;
    }

    protected <R> List<R> query(String sql, RowMapper<R> mapper, Object... params) {
        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bind(statement, params);
                try (ResultSet rs = statement.executeQuery()) {
                    List<R> rows = new ArrayList<>();
                    while (rs.next()) {
                        rows.add(mapper.map(rs));
                    }
                    return rows;
                }
            }
        });
    }

    protected <R> Optional<R> queryOne(String sql, RowMapper<R> mapper, Object... params) {
        return query(sql, mapper, params).stream().findFirst();
    }

    protected int queryCount(String sql, Object... params) {
        return queryOne(sql, rs -> rs.getInt(1), params).orElse(0);
    }

    protected int execute(String sql, Object... params) {
        return database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bind(statement, params);
                return statement.executeUpdate();
            }
        });
    }

    protected long executeInsert(String sql, Object... params) {
        return database.withConnection(connection -> {
            try (PreparedStatement statement =
                         connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
                bind(statement, params);
                statement.executeUpdate();
                try (ResultSet keys = statement.getGeneratedKeys()) {
                    if (!keys.next()) {
                        throw new SQLException("CSDL không trả về khóa chính vừa sinh");
                    }
                    return keys.getLong(1);
                }
            }
        });
    }

    /** Gửi nhiều dòng trong một lô để giảm số lần đi về CSDL. */
    protected void executeBatch(String sql, Collection<Object[]> rows) {
        if (rows.isEmpty()) {
            return;
        }
        database.withConnection(connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                for (Object[] row : rows) {
                    bind(statement, row);
                    statement.addBatch();
                }
                return statement.executeBatch();
            }
        });
    }

    private static void bind(PreparedStatement statement, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object value = params[i];
            statement.setObject(i + 1, value instanceof Enum<?> constant ? constant.name() : value);
        }
    }

    protected static Long nullableLong(ResultSet rs, String column) throws SQLException {
        long value = rs.getLong(column);
        return rs.wasNull() ? null : value;
    }
}
