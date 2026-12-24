package vn.qlda.service;

import java.time.LocalDate;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import vn.qlda.dao.ProjectDao;
import vn.qlda.dao.TaskDao;
import vn.qlda.dao.UserDao;
import vn.qlda.db.Database;
import vn.qlda.event.AppEvent;
import vn.qlda.event.EventBus;
import vn.qlda.exception.AccessDeniedException;
import vn.qlda.exception.ValidationException;
import vn.qlda.model.Project;
import vn.qlda.model.Role;
import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;
import vn.qlda.model.User;

/** Nghiệp vụ lập và quản lý dự án. */
public class ProjectService {

    private final Database database;
    private final ProjectDao projectDao;
    private final TaskDao taskDao;
    private final UserDao userDao;
    private final EventBus events;

    public ProjectService(Database database, ProjectDao projectDao, TaskDao taskDao, UserDao userDao,
                          EventBus events) {
        this.database = database;
        this.projectDao = projectDao;
        this.taskDao = taskDao;
        this.userDao = userDao;
        this.events = events;
    }

    public List<Project> findAll(User actor) {
        return actor.isAdmin() ? projectDao.findAll() : projectDao.findVisibleTo(actor.getId());
    }

    /** Lấy dự án và chắc chắn rằng người dùng được phép xem. */
    public Project getVisible(User actor, long projectId) {
        Project project = projectDao.findById(projectId)
                .orElseThrow(() -> new ValidationException("Dự án không còn tồn tại."));
        if (!canAccess(actor, project)) {
            throw new AccessDeniedException("Bạn không tham gia dự án này.");
        }
        return project;
    }

    private boolean canAccess(User actor, Project project) {
        return actor.isAdmin() || actor.getId().equals(project.getManagerId())
                || projectDao.isMember(project.getId(), actor.getId());
    }

    public List<User> findMembers(User actor, long projectId) {
        getVisible(actor, projectId);
        return projectDao.findMembers(projectId);
    }

    /** Tạo mới hoặc cập nhật dự án cùng danh sách thành viên trong một giao dịch. */
    public Project save(User actor, Project project, Collection<Long> memberIds) {
        validate(project);
        Long idBefore = project.getId();
        try {
            database.inTransaction(() -> store(actor, project, memberIds));
        } catch (RuntimeException e) {
            project.setId(idBefore); // thay đổi đã bị hủy, trả đối tượng về trạng thái cũ
            throw e;
        }
        events.publish(AppEvent.dataChanged(project.getId(), actor.getFullName()));
        return project;
    }

    private void store(User actor, Project project, Collection<Long> memberIds) {
        if (project.isNew()) {
            if (!AccessPolicy.canCreateProject(actor)) {
                throw new AccessDeniedException("Bạn không có quyền tạo dự án.");
            }
            if (!actor.isAdmin()) {
                project.setManagerId(actor.getId());
            }
            checkManager(project);
            projectDao.insert(project);
        } else {
            AccessPolicy.requireManage(actor, getVisible(actor, project.getId()));
            checkManager(project);
            checkTasksStayInside(project);
            projectDao.update(project);
        }
        saveMembers(project, memberIds);
    }

    private void validate(Project project) {
        project.setCode(Validator.requireText(project.getCode(), "Mã dự án", 20).toUpperCase());
        project.setName(Validator.requireText(project.getName(), "Tên dự án", 150));
        project.setDescription(Validator.optionalText(project.getDescription(), "Mô tả", 2000));
        Validator.check(project.getStartDate() != null && project.getEndDate() != null,
                "Hãy nhập ngày bắt đầu và ngày kết thúc.");
        Validator.check(!project.getEndDate().isBefore(project.getStartDate()),
                "Ngày kết thúc phải từ ngày bắt đầu trở đi.");
        Validator.check(project.getStatus() != null, "Hãy chọn trạng thái dự án.");
    }

    private void checkManager(Project project) {
        Validator.check(project.getManagerId() != null, "Hãy chọn người quản lý dự án.");
        User manager = userDao.findById(project.getManagerId())
                .orElseThrow(() -> new ValidationException("Người quản lý không tồn tại."));
        Validator.check(manager.isActive() && manager.getRole() != Role.MEMBER,
                "Người quản lý phải là tài khoản đang hoạt động, có vai trò Quản lý dự án hoặc Quản trị viên.");
    }

    private void checkTasksStayInside(Project project) {
        LocalDate start = project.getStartDate();
        LocalDate end = project.getEndDate();
        for (Task task : taskDao.search(TaskFilter.ofProject(project.getId()), null)) {
            Validator.check(!task.getStartDate().isBefore(start) && !task.getDueDate().isAfter(end),
                    "Công việc \"" + task.getTitle() + "\" nằm ngoài khung thời gian mới của dự án.");
        }
    }

    private void saveMembers(Project project, Collection<Long> memberIds) {
        Set<Long> members = new LinkedHashSet<>(memberIds);
        members.add(project.getManagerId()); // người quản lý luôn là thành viên
        for (User current : projectDao.findMembers(project.getId())) {
            if (!members.contains(current.getId())
                    && taskDao.countOpenAssigned(project.getId(), current.getId()) > 0) {
                throw new ValidationException("Không thể bỏ " + current.getFullName()
                        + " khỏi dự án vì người này còn công việc chưa hoàn thành.");
            }
        }
        projectDao.replaceMembers(project.getId(), members);
    }

    public void delete(User actor, long projectId) {
        AccessPolicy.requireManage(actor, getVisible(actor, projectId));
        projectDao.delete(projectId);
        // Dự án không còn nên máy chủ không tra được người nhận; mã 0 báo cho mọi máy tải lại danh sách
        events.publish(AppEvent.dataChanged(AppEvent.ALL_PROJECTS, actor.getFullName()));
    }
}
