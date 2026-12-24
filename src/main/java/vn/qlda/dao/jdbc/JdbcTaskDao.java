package vn.qlda.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import vn.qlda.dao.TaskDao;
import vn.qlda.db.Database;
import vn.qlda.exception.ConcurrentUpdateException;
import vn.qlda.model.Priority;
import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;
import vn.qlda.model.TaskStatus;

public class JdbcTaskDao extends JdbcCrudDao<Task> implements TaskDao {

    public JdbcTaskDao(Database database) {
        super(database);
    }

    @Override
    protected String table() {
        return "tasks";
    }

    @Override
    protected String baseSelect() {
        return """
                SELECT t.id, t.project_id, p.code AS project_code, t.title, t.description,
                       t.assignee_id, u.full_name AS assignee_name, t.priority, t.status,
                       t.start_date, t.due_date, t.progress, t.version, t.created_at, t.updated_at
                FROM tasks t JOIN projects p ON p.id = t.project_id
                             LEFT JOIN users u ON u.id = t.assignee_id""";
    }

    @Override
    protected String defaultOrder() {
        return "t.start_date, t.due_date, t.id";
    }

    @Override
    protected Task map(ResultSet rs) throws SQLException {
        Task task = new Task();
        task.setId(rs.getLong("id"));
        task.setProjectId(rs.getLong("project_id"));
        task.setProjectCode(rs.getString("project_code"));
        task.setTitle(rs.getString("title"));
        task.setDescription(rs.getString("description"));
        task.setAssigneeId(nullableLong(rs, "assignee_id"));
        task.setAssigneeName(rs.getString("assignee_name"));
        task.setPriority(Priority.valueOf(rs.getString("priority")));
        task.setStatus(TaskStatus.valueOf(rs.getString("status")));
        task.setStartDate(rs.getObject("start_date", LocalDate.class));
        task.setDueDate(rs.getObject("due_date", LocalDate.class));
        task.setProgress(rs.getInt("progress"));
        task.setVersion(rs.getInt("version"));
        task.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        task.setUpdatedAt(rs.getObject("updated_at", LocalDateTime.class));
        return task;
    }

    @Override
    protected long doInsert(Task task) {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        task.setCreatedAt(now);
        task.setUpdatedAt(now);
        task.setVersion(0);
        return executeInsert("""
                        INSERT INTO tasks (project_id, title, description, assignee_id, priority, status,
                                           start_date, due_date, progress, version, created_at, updated_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, 0, ?, ?)""",
                task.getProjectId(), task.getTitle(), task.getDescription(), task.getAssigneeId(),
                task.getPriority(), task.getStatus(), task.getStartDate(), task.getDueDate(),
                task.getProgress(), now, now);
    }

    /**
     * Cập nhật với khóa lạc quan: chỉ ghi khi số phiên bản trong CSDL còn đúng bằng số phiên bản lúc đọc.
     */
    @Override
    public void update(Task task) {
        LocalDateTime now = LocalDateTime.now().withNano(0);
        int changed = execute("""
                        UPDATE tasks SET title = ?, description = ?, assignee_id = ?, priority = ?, status = ?,
                               start_date = ?, due_date = ?, progress = ?, updated_at = ?, version = version + 1
                        WHERE id = ? AND version = ?""",
                task.getTitle(), task.getDescription(), task.getAssigneeId(), task.getPriority(),
                task.getStatus(), task.getStartDate(), task.getDueDate(), task.getProgress(), now,
                task.getId(), task.getVersion());
        if (changed == 0) {
            throw new ConcurrentUpdateException(
                    "Công việc \"" + task.getTitle() + "\" vừa được người khác thay đổi. Hãy tải lại rồi thử lại.");
        }
        task.setVersion(task.getVersion() + 1);
        task.setUpdatedAt(now);
    }

    @Override
    public List<Task> search(TaskFilter filter, Long visibleToUserId) {
        StringBuilder where = new StringBuilder(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (filter.projectId() != null) {
            where.append(" AND t.project_id = ?");
            params.add(filter.projectId());
        }
        if (filter.assigneeId() != null) {
            where.append(" AND t.assignee_id = ?");
            params.add(filter.assigneeId());
        }
        if (filter.status() != null) {
            where.append(" AND t.status = ?");
            params.add(filter.status());
        }
        if (filter.keyword() != null && !filter.keyword().isBlank()) {
            where.append(" AND LOWER(t.title) LIKE ? ESCAPE '!'");
            params.add("%" + escapeLike(filter.keyword().trim().toLowerCase()) + "%");
        }
        if (filter.overdueOnly()) {
            where.append(" AND t.due_date < ? AND t.status <> ?");
            params.add(LocalDate.now());
            params.add(TaskStatus.DONE);
        }
        if (visibleToUserId != null) {
            where.append(" AND (p.manager_id = ? OR EXISTS (SELECT 1 FROM project_members pm"
                    + " WHERE pm.project_id = p.id AND pm.user_id = ?))");
            params.add(visibleToUserId);
            params.add(visibleToUserId);
        }
        return query(baseSelect() + where + " ORDER BY " + defaultOrder(), this::map, params.toArray());
    }

    /** Ký tự đại diện do người dùng gõ vào phải được hiểu là ký tự thường. */
    private static String escapeLike(String text) {
        return text.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    @Override
    public Map<Long, Set<Long>> findDependencies(long projectId) {
        Map<Long, Set<Long>> result = new HashMap<>();
        query("""
                        SELECT d.task_id, d.predecessor_id
                        FROM task_dependencies d JOIN tasks t ON t.id = d.task_id
                        WHERE t.project_id = ?""",
                rs -> result.computeIfAbsent(rs.getLong(1), key -> new HashSet<>()).add(rs.getLong(2)),
                projectId);
        return result;
    }

    @Override
    public void replaceDependencies(long taskId, Collection<Long> predecessorIds) {
        execute("DELETE FROM task_dependencies WHERE task_id = ?", taskId);
        executeBatch("INSERT INTO task_dependencies (task_id, predecessor_id) VALUES (?, ?)",
                predecessorIds.stream().distinct().map(id -> new Object[]{taskId, id}).toList());
    }

    @Override
    public int countOpenAssigned(long projectId, long userId) {
        return queryCount("SELECT COUNT(*) FROM tasks WHERE project_id = ? AND assignee_id = ? AND status <> ?",
                projectId, userId, TaskStatus.DONE);
    }
}
