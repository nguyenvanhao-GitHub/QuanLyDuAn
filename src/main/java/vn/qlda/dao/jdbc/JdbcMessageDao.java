package vn.qlda.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import vn.qlda.dao.MessageDao;
import vn.qlda.db.Database;
import vn.qlda.model.ChatMessage;

public class JdbcMessageDao extends JdbcSupport implements MessageDao {

    public JdbcMessageDao(Database database) {
        super(database);
    }

    private static ChatMessage map(ResultSet rs) throws SQLException {
        ChatMessage message = new ChatMessage(rs.getLong("project_id"), rs.getLong("sender_id"),
                rs.getString("sender_name"), rs.getString("content"),
                rs.getObject("sent_at", LocalDateTime.class));
        message.setId(rs.getLong("id"));
        return message;
    }

    @Override
    public ChatMessage insert(ChatMessage message) {
        message.setId(executeInsert(
                "INSERT INTO messages (project_id, sender_id, content, sent_at) VALUES (?, ?, ?, ?)",
                message.getProjectId(), message.getSenderId(), message.getContent(), message.getSentAt()));
        return message;
    }

    @Override
    public List<ChatMessage> findRecent(long projectId, int limit) {
        List<ChatMessage> messages = new ArrayList<>(query("""
                SELECT m.id, m.project_id, m.sender_id, u.full_name AS sender_name, m.content, m.sent_at
                FROM messages m JOIN users u ON u.id = m.sender_id
                WHERE m.project_id = ? ORDER BY m.id DESC LIMIT ?""", JdbcMessageDao::map, projectId, limit));
        Collections.reverse(messages);
        return messages;
    }
}
