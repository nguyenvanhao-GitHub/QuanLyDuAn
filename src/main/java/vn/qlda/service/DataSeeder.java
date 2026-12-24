package vn.qlda.service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import vn.qlda.dao.MessageDao;
import vn.qlda.dao.ProgressLogDao;
import vn.qlda.dao.ProjectDao;
import vn.qlda.dao.TaskDao;
import vn.qlda.dao.UserDao;
import vn.qlda.db.Database;
import vn.qlda.model.ChatMessage;
import vn.qlda.model.Priority;
import vn.qlda.model.ProgressLog;
import vn.qlda.model.Project;
import vn.qlda.model.ProjectStatus;
import vn.qlda.model.Role;
import vn.qlda.model.Task;
import vn.qlda.model.TaskStatus;
import vn.qlda.model.User;

/**
 * Nạp dữ liệu ban đầu khi CSDL còn trống: luôn có tài khoản quản trị, và dữ liệu mẫu nếu được bật.
 * Ngày tháng tính theo ngày chạy đầu tiên để dữ liệu mẫu lúc nào cũng hợp lý.
 */
public class DataSeeder {

    private final Database database;
    private final UserDao userDao;
    private final ProjectDao projectDao;
    private final TaskDao taskDao;
    private final ProgressLogDao logDao;
    private final MessageDao messageDao;
    private final PasswordHasher hasher;
    private final LocalDate today = LocalDate.now();

    public DataSeeder(Database database, UserDao userDao, ProjectDao projectDao, TaskDao taskDao,
                      ProgressLogDao logDao, MessageDao messageDao, PasswordHasher hasher) {
        this.database = database;
        this.userDao = userDao;
        this.projectDao = projectDao;
        this.taskDao = taskDao;
        this.logDao = logDao;
        this.messageDao = messageDao;
        this.hasher = hasher;
    }

    public void seedIfEmpty(boolean demo) {
        database.inTransaction(() -> {
            if (!userDao.findAll().isEmpty()) {
                return;
            }
            User admin = user("admin", "admin123", "Quản trị hệ thống", Role.ADMIN);
            if (demo) {
                seedDemo(admin);
            }
        });
    }

    private void seedDemo(User admin) {
        User manager = user("quanly", "quanly123", "Trần Thu Hà", Role.MANAGER);
        User an = user("an", "123456", "Nguyễn Minh An", Role.MEMBER);
        User binh = user("binh", "123456", "Lê Thanh Bình", Role.MEMBER);
        User chi = user("chi", "123456", "Phạm Linh Chi", Role.MEMBER);
        User dung = user("dung", "123456", "Vũ Quang Dũng", Role.MEMBER);

        seedShop(manager, an, binh, chi, dung);
        seedLibrary(manager, an, chi);
        seedAttendance(admin, binh, dung);
    }

    private void seedShop(User manager, User an, User binh, User chi, User dung) {
        Project shop = project("WEB01", "Website bán hàng", "Xây dựng website bán hàng có giỏ hàng, đặt hàng "
                + "và trang quản trị.", manager, -30, 30, ProjectStatus.ACTIVE, an, binh, chi, dung);
        Task survey = task(shop, "Khảo sát yêu cầu", an, Priority.HIGH, -30, -25, 100, TaskStatus.DONE);
        Task database1 = task(shop, "Thiết kế cơ sở dữ liệu", binh, Priority.HIGH, -24, -18, 100,
                TaskStatus.DONE, survey);
        Task design = task(shop, "Thiết kế giao diện", chi, Priority.MEDIUM, -24, -14, 100,
                TaskStatus.DONE, survey);
        Task backend = task(shop, "Lập trình chức năng đặt hàng", binh, Priority.URGENT, -17, 1, 80,
                TaskStatus.IN_PROGRESS, database1);
        Task frontend = task(shop, "Lập trình trang sản phẩm", dung, Priority.HIGH, -13, -1, 90,
                TaskStatus.IN_PROGRESS, design);
        Task admin = task(shop, "Lập trình trang quản trị", an, Priority.MEDIUM, -13, 4, 100,
                TaskStatus.REVIEW, design);
        Task testing = task(shop, "Kiểm thử tích hợp", chi, Priority.HIGH, 5, 16, 0,
                TaskStatus.TODO, backend, frontend, admin);
        task(shop, "Viết tài liệu hướng dẫn", an, Priority.LOW, 5, 12, 0, TaskStatus.TODO, admin);
        task(shop, "Triển khai và bàn giao", manager, Priority.HIGH, 17, 28, 0, TaskStatus.TODO, testing);

        log(survey, an, 100, "Đã thống nhất yêu cầu với khách hàng");
        log(database1, binh, 100, "Hoàn thành sơ đồ và tập lệnh tạo bảng");
        log(design, chi, 100, "Đã duyệt giao diện");
        log(backend, binh, 60, "Xong giỏ hàng");
        log(backend, binh, 80, "Xong đặt hàng, còn gửi email xác nhận");
        log(frontend, dung, 90, "Còn phần lọc sản phẩm");
        log(admin, an, 100, "Đã xong, nhờ chị duyệt");

        chat(shop, manager, "Mọi người cập nhật tiến độ trước 17 giờ hằng ngày nhé.");
        chat(shop, dung, "Phần lọc sản phẩm em xin thêm một ngày ạ.");
        chat(shop, manager, "Được em, nhớ ghi chú vào công việc.");
    }

    private void seedLibrary(User manager, User an, User chi) {
        Project library = project("TV02", "Phần mềm quản lý thư viện", "Quản lý sách, độc giả và mượn trả.",
                manager, -12, 40, ProjectStatus.ACTIVE, an, chi);
        Task analysis = task(library, "Phân tích nghiệp vụ mượn trả", chi, Priority.HIGH, -12, -6, 100,
                TaskStatus.DONE);
        Task model = task(library, "Thiết kế lớp và cơ sở dữ liệu", an, Priority.HIGH, -5, 2, 70,
                TaskStatus.IN_PROGRESS, analysis);
        task(library, "Lập trình quản lý sách", an, Priority.MEDIUM, 3, 14, 0, TaskStatus.TODO, model);
        task(library, "Lập trình mượn trả", chi, Priority.MEDIUM, 3, 20, 0, TaskStatus.TODO, model);
        log(analysis, chi, 100, "Đã mô tả 6 quy trình");
        log(model, an, 70, "Còn bảng phiếu phạt");
    }

    private void seedAttendance(User admin, User binh, User dung) {
        Project attendance = project("DD03", "Điểm danh bằng mã QR", "Điểm danh lớp học bằng cách quét mã QR.",
                admin, 10, 60, ProjectStatus.PLANNING, binh, dung);
        Task idea = task(attendance, "Lập kế hoạch và phân công", binh, Priority.MEDIUM, 10, 14, 0, TaskStatus.TODO);
        task(attendance, "Thử nghiệm quét mã", dung, Priority.MEDIUM, 15, 24, 0, TaskStatus.TODO, idea);
    }

    private User user(String username, String password, String fullName, Role role) {
        User user = new User(username, fullName, username + "@example.com", role);
        user.setPasswordHash(hasher.hash(password.toCharArray()));
        return userDao.insert(user);
    }

    private Project project(String code, String name, String description, User manager, int from, int to,
                            ProjectStatus status, User... members) {
        Project project = new Project();
        project.setCode(code);
        project.setName(name);
        project.setDescription(description);
        project.setManagerId(manager.getId());
        project.setStartDate(today.plusDays(from));
        project.setEndDate(today.plusDays(to));
        project.setStatus(status);
        projectDao.insert(project);
        List<Long> ids = new ArrayList<>(List.of(manager.getId()));
        for (User member : members) {
            ids.add(member.getId());
        }
        projectDao.replaceMembers(project.getId(), ids);
        return project;
    }

    private Task task(Project project, String title, User assignee, Priority priority, int from, int to,
                      int progress, TaskStatus status, Task... predecessors) {
        Task task = new Task();
        task.setProjectId(project.getId());
        task.setTitle(title);
        task.setAssigneeId(assignee.getId());
        task.setPriority(priority);
        task.setStatus(status);
        task.setStartDate(today.plusDays(from));
        task.setDueDate(today.plusDays(to));
        task.setProgress(progress);
        taskDao.insert(task);
        taskDao.replaceDependencies(task.getId(), List.of(predecessors).stream().map(Task::getId).toList());
        return task;
    }

    private void log(Task task, User user, int progress, String note) {
        logDao.insert(new ProgressLog(task.getId(), user.getId(), progress, note));
    }

    private void chat(Project project, User sender, String content) {
        messageDao.insert(new ChatMessage(project.getId(), sender.getId(), sender.getFullName(), content,
                LocalDateTime.now().withNano(0)));
    }
}
