package vn.qlda.dao.jdbc;

import java.time.LocalDateTime;
import java.util.List;

import vn.qlda.dao.BackupDao;
import vn.qlda.db.Database;
import vn.qlda.model.BackupData;
import vn.qlda.model.BackupData.Link;
import vn.qlda.model.ChatMessage;
import vn.qlda.model.ProgressLog;

public class JdbcBackupDao extends JdbcSupport implements BackupDao {

    /** Thứ tự xóa: bảng con trước, bảng cha sau, để không vướng khóa ngoại. */
    private static final List<String> TABLES_CHILD_FIRST = List.of(
            "sessions", "messages", "progress_logs", "task_dependencies",
            "tasks", "project_members", "projects", "users");

    public JdbcBackupDao(Database database) {
        super(database);
    }

    @Override
    public BackupData exportAll() {
        return new BackupData(LocalDateTime.now().withNano(0),
                new JdbcUserDao(database).findAll(),
                new JdbcProjectDao(database).findAll(),
                links("SELECT project_id, user_id FROM project_members"),
                new JdbcTaskDao(database).findAll(),
                links("SELECT task_id, predecessor_id FROM task_dependencies"),
                query("SELECT id, task_id, user_id, progress, note, created_at FROM progress_logs ORDER BY id",
                        rs -> {
                            ProgressLog log = new ProgressLog();
                            log.setId(rs.getLong("id"));
                            log.setTaskId(rs.getLong("task_id"));
                            log.setUserId(rs.getLong("user_id"));
                            log.setProgress(rs.getInt("progress"));
                            log.setNote(rs.getString("note"));
                            log.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
                            return log;
                        }),
                query("SELECT id, project_id, sender_id, content, sent_at FROM messages ORDER BY id",
                        rs -> {
                            ChatMessage message = new ChatMessage(rs.getLong("project_id"), rs.getLong("sender_id"),
                                    null, rs.getString("content"), rs.getObject("sent_at", LocalDateTime.class));
                            message.setId(rs.getLong("id"));
                            return message;
                        }));
    }

    private List<Link> links(String sql) {
        return query(sql, rs -> new Link(rs.getLong(1), rs.getLong(2)));
    }

    @Override
    public void importAll(BackupData data) {
        for (String table : TABLES_CHILD_FIRST) {
            execute("DELETE FROM " + table);
        }
        executeBatch("""
                        INSERT INTO users (id, username, password_hash, full_name, email, role, active, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
                data.users().stream().map(u -> new Object[]{u.getId(), u.getUsername(), u.getPasswordHash(),
                        u.getFullName(), u.getEmail(), u.getRole(), u.isActive(), u.getCreatedAt()}).toList());
        executeBatch("""
                        INSERT INTO projects (id, code, name, description, manager_id, start_date, end_date,
                                              status, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                data.projects().stream().map(p -> new Object[]{p.getId(), p.getCode(), p.getName(),
                        p.getDescription(), p.getManagerId(), p.getStartDate(), p.getEndDate(), p.getStatus(),
                        p.getCreatedAt()}).toList());
        executeBatch("INSERT INTO project_members (project_id, user_id) VALUES (?, ?)", rows(data.projectMembers()));
        executeBatch("""
                        INSERT INTO tasks (id, project_id, title, description, assignee_id, priority, status,
                                           start_date, due_date, progress, version, created_at, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)""",
                data.tasks().stream().map(t -> new Object[]{t.getId(), t.getProjectId(), t.getTitle(),
                        t.getDescription(), t.getAssigneeId(), t.getPriority(), t.getStatus(), t.getStartDate(),
                        t.getDueDate(), t.getProgress(), t.getVersion(), t.getCreatedAt(),
                        t.getUpdatedAt()}).toList());
        executeBatch("INSERT INTO task_dependencies (task_id, predecessor_id) VALUES (?, ?)",
                rows(data.taskDependencies()));
        executeBatch("""
                        INSERT INTO progress_logs (id, task_id, user_id, progress, note, created_at)
                        VALUES (?, ?, ?, ?, ?, ?)""",
                data.progressLogs().stream().map(l -> new Object[]{l.getId(), l.getTaskId(), l.getUserId(),
                        l.getProgress(), l.getNote(), l.getCreatedAt()}).toList());
        executeBatch("INSERT INTO messages (id, project_id, sender_id, content, sent_at) VALUES (?, ?, ?, ?, ?)",
                data.messages().stream().map(m -> new Object[]{m.getId(), m.getProjectId(), m.getSenderId(),
                        m.getContent(), m.getSentAt()}).toList());
    }

    private static List<Object[]> rows(List<Link> links) {
        return links.stream().map(link -> new Object[]{link.leftId(), link.rightId()}).toList();
    }
}
