package vn.qlda.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.Optional;

import vn.qlda.dao.UserDao;
import vn.qlda.db.Database;
import vn.qlda.model.Role;
import vn.qlda.model.User;

public class JdbcUserDao extends JdbcCrudDao<User> implements UserDao {

    static final String COLUMNS =
            "t.id, t.username, t.password_hash, t.full_name, t.email, t.role, t.active, t.created_at";

    public JdbcUserDao(Database database) {
        super(database);
    }

    @Override
    protected String table() {
        return "users";
    }

    @Override
    protected String baseSelect() {
        return "SELECT " + COLUMNS + " FROM users t";
    }

    @Override
    protected String defaultOrder() {
        return "t.full_name";
    }

    @Override
    protected User map(ResultSet rs) throws SQLException {
        return mapUser(rs);
    }

    static User mapUser(ResultSet rs) throws SQLException {
        User user = new User();
        user.setId(rs.getLong("id"));
        user.setUsername(rs.getString("username"));
        user.setPasswordHash(rs.getString("password_hash"));
        user.setFullName(rs.getString("full_name"));
        user.setEmail(rs.getString("email"));
        user.setRole(Role.valueOf(rs.getString("role")));
        user.setActive(rs.getBoolean("active"));
        user.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return user;
    }

    @Override
    protected long doInsert(User user) {
        user.setCreatedAt(LocalDateTime.now().withNano(0));
        return executeInsert("""
                        INSERT INTO users (username, password_hash, full_name, email, role, active, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?)""",
                user.getUsername(), user.getPasswordHash(), user.getFullName(), user.getEmail(),
                user.getRole(), user.isActive(), user.getCreatedAt());
    }

    @Override
    public void update(User user) {
        execute("UPDATE users SET full_name = ?, email = ?, role = ?, active = ? WHERE id = ?",
                user.getFullName(), user.getEmail(), user.getRole(), user.isActive(), user.getId());
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return queryOne(baseSelect() + " WHERE t.username = ?", this::map, username);
    }

    @Override
    public void updatePassword(long userId, String passwordHash) {
        execute("UPDATE users SET password_hash = ? WHERE id = ?", passwordHash, userId);
    }

    @Override
    public int countActiveAdmins() {
        return queryCount("SELECT COUNT(*) FROM users WHERE role = ? AND active = ?", Role.ADMIN, true);
    }
}
