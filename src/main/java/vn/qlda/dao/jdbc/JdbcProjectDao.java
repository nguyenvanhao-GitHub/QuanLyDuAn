package vn.qlda.dao.jdbc;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import vn.qlda.dao.ProjectDao;
import vn.qlda.db.Database;
import vn.qlda.model.Project;
import vn.qlda.model.ProjectStatus;
import vn.qlda.model.User;

public class JdbcProjectDao extends JdbcCrudDao<Project> implements ProjectDao {

    public JdbcProjectDao(Database database) {
        super(database);
    }

    @Override
    protected String table() {
        return "projects";
    }

    @Override
    protected String baseSelect() {
        return """
                SELECT t.id, t.code, t.name, t.description, t.manager_id, m.full_name AS manager_name,
                       t.start_date, t.end_date, t.status, t.created_at
                FROM projects t JOIN users m ON m.id = t.manager_id""";
    }

    @Override
    protected String defaultOrder() {
        return "t.start_date DESC, t.code";
    }

    @Override
    protected Project map(ResultSet rs) throws SQLException {
        Project project = new Project();
        project.setId(rs.getLong("id"));
        project.setCode(rs.getString("code"));
        project.setName(rs.getString("name"));
        project.setDescription(rs.getString("description"));
        project.setManagerId(rs.getLong("manager_id"));
        project.setManagerName(rs.getString("manager_name"));
        project.setStartDate(rs.getObject("start_date", LocalDate.class));
        project.setEndDate(rs.getObject("end_date", LocalDate.class));
        project.setStatus(ProjectStatus.valueOf(rs.getString("status")));
        project.setCreatedAt(rs.getObject("created_at", LocalDateTime.class));
        return project;
    }

    @Override
    protected long doInsert(Project project) {
        project.setCreatedAt(LocalDateTime.now().withNano(0));
        return executeInsert("""
                        INSERT INTO projects (code, name, description, manager_id, start_date, end_date, status, created_at)
                        VALUES (?, ?, ?, ?, ?, ?, ?, ?)""",
                project.getCode(), project.getName(), project.getDescription(), project.getManagerId(),
                project.getStartDate(), project.getEndDate(), project.getStatus(), project.getCreatedAt());
    }

    @Override
    public void update(Project project) {
        execute("""
                        UPDATE projects SET code = ?, name = ?, description = ?, manager_id = ?,
                               start_date = ?, end_date = ?, status = ?
                        WHERE id = ?""",
                project.getCode(), project.getName(), project.getDescription(), project.getManagerId(),
                project.getStartDate(), project.getEndDate(), project.getStatus(), project.getId());
    }

    @Override
    public List<Project> findVisibleTo(long userId) {
        return query(baseSelect() + """
                 WHERE t.manager_id = ?
                    OR EXISTS (SELECT 1 FROM project_members pm WHERE pm.project_id = t.id AND pm.user_id = ?)
                ORDER BY\s""" + defaultOrder(), this::map, userId, userId);
    }

    @Override
    public List<User> findMembers(long projectId) {
        return query("SELECT " + JdbcUserDao.COLUMNS + """
                 FROM users t JOIN project_members pm ON pm.user_id = t.id
                WHERE pm.project_id = ? ORDER BY t.full_name""", JdbcUserDao::mapUser, projectId);
    }

    @Override
    public boolean isMember(long projectId, long userId) {
        return queryCount("SELECT COUNT(*) FROM project_members WHERE project_id = ? AND user_id = ?",
                projectId, userId) > 0;
    }

    @Override
    public void replaceMembers(long projectId, Collection<Long> userIds) {
        execute("DELETE FROM project_members WHERE project_id = ?", projectId);
        executeBatch("INSERT INTO project_members (project_id, user_id) VALUES (?, ?)",
                userIds.stream().distinct().map(userId -> new Object[]{projectId, userId}).toList());
    }
}
