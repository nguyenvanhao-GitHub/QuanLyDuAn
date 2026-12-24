package vn.qlda.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;

import vn.qlda.dao.ProgressLogDao;
import vn.qlda.db.Database;
import vn.qlda.model.ProgressLog;

public class JdbcProgressLogDao extends JdbcSupport implements ProgressLogDao {

    private static final String SELECT = """
            SELECT l.id, l.task_id, k.title AS task_title, l.user_id, u.full_name AS user_name,
                   l.progress, l.note, l.created_at
            FROM progress_logs l JOIN tasks k ON k.id = l.task_id
                                 JOIN projects p ON p.id = k.project_id
                                 JOIN users u ON u.id = l.user_id""";

    public JdbcProgressLogDao(Database database) {
        super(database);
    }

    private static ProgressLog map(ResultSet rs) throws SQLException {
        ProgressLog log = new ProgressLog();
        log.setId(rs.getLong("id"));
        log.setTaskId(rs.getLong("task_id"));
        log.setTaskTitle(rs.getString("task_title"));
        log.setUserId(rs.getLong("user_id"));
        log.setUserName(rs.getString("user_name"));
        log.setProgress(rs.getInt("progress"));
        log.setNote(rs.getString("note"));
        log.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return log;
    }

    @Override
    public ProgressLog insert(ProgressLog log) {
        log.setId(executeInsert(
                "INSERT INTO progress_logs (task_id, user_id, progress, note, created_at) VALUES (?, ?, ?, ?, ?)",
                log.getTaskId(), log.getUserId(), log.getProgress(), log.getNote(), log.getCreatedAt()));
        return log;
    }

    @Override
    public List<ProgressLog> findByTask(long taskId) {
        return query(SELECT + " WHERE l.task_id = ? ORDER BY l.created_at DESC, l.id DESC",
                JdbcProgressLogDao::map, taskId);
    }

    @Override
    public List<ProgressLog> findRecent(Long visibleToUserId, int limit) {
        String order = " ORDER BY l.created_at DESC, l.id DESC LIMIT ?";
        if (visibleToUserId == null) {
            return query(SELECT + order, JdbcProgressLogDao::map, limit);
        }
        return query(SELECT + " WHERE p.manager_id = ? OR EXISTS (SELECT 1 FROM project_members pm"
                + " WHERE pm.project_id = p.id AND pm.user_id = ?)" + order, JdbcProgressLogDao::map, visibleToUserId, visibleToUserId, limit);
    }
}
