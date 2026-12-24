package vn.qlda.dao.jdbc;

import java.time.LocalDateTime;
import java.util.Optional;

import vn.qlda.dao.SessionDao;
import vn.qlda.db.Database;

public class JdbcSessionDao extends JdbcSupport implements SessionDao {

    public JdbcSessionDao(Database database) {
        super(database);
    }

    @Override
    public void insert(String tokenHash, long userId, LocalDateTime expiresAt) {
        execute("INSERT INTO sessions (token_hash, user_id, expires_at) VALUES (?, ?, ?)",
                tokenHash, userId, expiresAt);
    }

    @Override
    public Optional<Long> findUserId(String tokenHash, LocalDateTime now) {
        return queryOne("SELECT user_id FROM sessions WHERE token_hash = ? AND expires_at > ?",
                rs -> rs.getLong(1), tokenHash, now);
    }

    @Override
    public void delete(String tokenHash) {
        execute("DELETE FROM sessions WHERE token_hash = ?", tokenHash);
    }

    @Override
    public void deleteExpired(LocalDateTime now) {
        execute("DELETE FROM sessions WHERE expires_at <= ?", now);
    }
}
