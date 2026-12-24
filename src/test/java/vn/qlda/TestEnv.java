package vn.qlda;

import java.nio.file.Path;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;

import vn.qlda.config.AppConfig;
import vn.qlda.db.Database;
import vn.qlda.model.Priority;
import vn.qlda.model.Project;
import vn.qlda.model.ProjectStatus;
import vn.qlda.model.Role;
import vn.qlda.model.Task;
import vn.qlda.model.User;

/**
 * Môi trường kiểm thử: mỗi bài kiểm thử có một CSDL H2 trong bộ nhớ riêng.
 * Chạy trên MySQL/MariaDB bằng cách đặt -Dtest.db.url, -Dtest.db.user, -Dtest.db.password.
 */
public final class TestEnv implements AutoCloseable {

    public final AppContext context;
    public final User admin;
    public final User manager;
    public final User member;
    public final User outsider;
    public final LocalDate today = LocalDate.now();

    public TestEnv(Path backupDir) {
        Properties p = new Properties();
        p.setProperty("db.url", System.getProperty("test.db.url", "jdbc:h2:mem:" + UUID.randomUUID()
                + ";MODE=MySQL;DATABASE_TO_LOWER=TRUE;CASE_INSENSITIVE_IDENTIFIERS=TRUE;DB_CLOSE_DELAY=-1"));
        p.setProperty("db.user", System.getProperty("test.db.user", "sa"));
        p.setProperty("db.password", System.getProperty("test.db.password", ""));
        p.setProperty("db.seed.demo", "false");
        p.setProperty("backup.dir", backupDir.toString());
        p.setProperty("backup.keep", "2");
        p.setProperty("password.iterations", "1000"); // chạy nhanh khi kiểm thử
        AppConfig config = AppConfig.of(p);
        if (System.getProperty("test.db.url") != null) {
            wipe(config);
        }
        context = new AppContext(config);
        admin = context.authService().login("admin", "admin123".toCharArray()).user();
        manager = createUser("quanly", Role.MANAGER);
        member = createUser("thanhvien", Role.MEMBER);
        outsider = createUser("nguoingoai", Role.MEMBER);
    }

    private static void wipe(AppConfig config) {
        try (Database db = Database.open(config)) {
            db.withConnection(connection -> {
                try (Statement st = connection.createStatement()) {
                    for (String table : List.of("sessions", "messages", "progress_logs", "task_dependencies",
                            "tasks", "project_members", "projects", "users")) {
                        st.executeUpdate("DELETE FROM " + table);
                    }
                }
                return null;
            });
        }
    }

    private User createUser(String username, Role role) {
        return context.userService().create(admin, new User(username, "Người dùng " + username, null, role),
                "matkhau1".toCharArray());
    }

    public String login(User user) {
        return context.authService().login(user.getUsername(), "matkhau1".toCharArray()).token();
    }

    /** Dự án đang thực hiện, kéo dài 30 ngày quanh hôm nay, gồm quản lý và một thành viên. */
    public Project project(String code) {
        Project project = new Project();
        project.setCode(code);
        project.setName("Dự án thử nghiệm " + code);
        project.setStartDate(today.minusDays(10));
        project.setEndDate(today.plusDays(20));
        project.setStatus(ProjectStatus.ACTIVE);
        return context.projectService().save(manager, project, Set.of(member.getId()));
    }

    public Task newTask(Project project, String title, int from, int to) {
        Task task = new Task();
        task.setProjectId(project.getId());
        task.setTitle(title);
        task.setPriority(Priority.MEDIUM);
        task.setAssigneeId(member.getId());
        task.setStartDate(today.plusDays(from));
        task.setDueDate(today.plusDays(to));
        return task;
    }

    public Task task(Project project, String title, int from, int to, Task... predecessors) {
        Task task = newTask(project, title, from, to);
        context.taskService().save(manager, task, List.of(predecessors).stream().map(Task::getId).toList(), false);
        return task;
    }

    @Override
    public void close() {
        context.close();
    }
}
