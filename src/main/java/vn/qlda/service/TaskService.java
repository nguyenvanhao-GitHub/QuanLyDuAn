package vn.qlda.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import vn.qlda.dao.ProgressLogDao;
import vn.qlda.dao.ProjectDao;
import vn.qlda.dao.TaskDao;
import vn.qlda.db.Database;
import vn.qlda.event.AppEvent;
import vn.qlda.event.EventBus;
import vn.qlda.exception.AccessDeniedException;
import vn.qlda.exception.ValidationException;
import vn.qlda.model.ProgressLog;
import vn.qlda.model.Project;
import vn.qlda.model.ProjectStatus;
import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;
import vn.qlda.model.TaskStatus;
import vn.qlda.model.User;
import vn.qlda.util.Formats;

/** Nghiệp vụ phân công công việc, sắp lịch và theo dõi tiến độ. */
public class TaskService {

    private final Database database;
    private final TaskDao taskDao;
    private final ProjectDao projectDao;
    private final ProgressLogDao logDao;
    private final ProjectService projectService;
    private final EventBus events;

    public TaskService(Database database, TaskDao taskDao, ProjectDao projectDao, ProgressLogDao logDao,
                       ProjectService projectService, EventBus events) {
        this.database = database;
        this.taskDao = taskDao;
        this.projectDao = projectDao;
        this.logDao = logDao;
        this.projectService = projectService;
        this.events = events;
    }

    public List<Task> search(User actor, TaskFilter filter) {
        return taskDao.search(filter, AccessPolicy.visibilityOf(actor));
    }

    public Map<Long, Set<Long>> findDependencies(User actor, long projectId) {
        projectService.getVisible(actor, projectId);
        return taskDao.findDependencies(projectId);
    }

    public List<ProgressLog> findHistory(User actor, long taskId) {
        projectService.getVisible(actor, load(taskId).getProjectId());
        return logDao.findByTask(taskId);
    }

    public List<ProgressLog> findRecentLogs(User actor, int limit) {
        return logDao.findRecent(AccessPolicy.visibilityOf(actor), limit);
    }

    /**
     * Tạo mới hoặc sửa công việc cùng các công việc tiền nhiệm.
     *
     * @param cascade {@code true}: tự dời các công việc phía sau nếu lịch mới chồng lên chúng;
     *                {@code false}: từ chối và báo rõ công việc nào bị ảnh hưởng
     * @return số công việc phía sau đã được dời lịch
     */
    public int save(User actor, Task task, Collection<Long> predecessorIds, boolean cascade) {
        validate(task);
        Long idBefore = task.getId();
        int versionBefore = task.getVersion();
        SaveResult result;
        try {
            result = database.inTransaction(() -> store(actor, task, predecessorIds, cascade));
        } catch (RuntimeException e) {
            // CSDL đã hủy thay đổi thì đối tượng trong bộ nhớ cũng phải trở về như cũ, để còn lưu lại được
            task.setId(idBefore);
            task.setVersion(versionBefore);
            throw e;
        }
        events.publish(AppEvent.dataChanged(task.getProjectId(), actor.getFullName()));
        if (result.reassigned() && !task.getAssigneeId().equals(actor.getId())) {
            events.publish(AppEvent.notification(task.getProjectId(), actor.getFullName(),
                    "Bạn được giao công việc \"" + task.getTitle() + "\"", Set.of(task.getAssigneeId())));
        }
        return result.moved();
    }

    private record SaveResult(int moved, boolean reassigned) {
    }

    private SaveResult store(User actor, Task task, Collection<Long> predecessorIds, boolean cascade) {
        Project project = projectService.getVisible(actor, task.getProjectId());
        AccessPolicy.requireManage(actor, project);
        checkInsideProject(project, task);
        checkAssignee(task);

        Long oldAssignee = null;
        if (task.isNew()) {
            taskDao.insert(task);
        } else {
            oldAssignee = load(task.getId()).getAssigneeId();
            taskDao.update(task);
        }
        taskDao.replaceDependencies(task.getId(), predecessorIds);
        int moved = checkSchedule(project, task, cascade);
        boolean reassigned = task.getAssigneeId() != null && !task.getAssigneeId().equals(oldAssignee);
        return new SaveResult(moved, reassigned);
    }

    private static void validate(Task task) {
        task.setTitle(Validator.requireText(task.getTitle(), "Tên công việc", 200));
        task.setDescription(Validator.optionalText(task.getDescription(), "Mô tả", 2000));
        Validator.check(task.getProjectId() != null, "Hãy chọn dự án.");
        Validator.check(task.getPriority() != null, "Hãy chọn mức ưu tiên.");
        Validator.check(task.getStartDate() != null && task.getDueDate() != null,
                "Hãy nhập ngày bắt đầu và hạn hoàn thành.");
        Validator.check(!task.getDueDate().isBefore(task.getStartDate()),
                "Hạn hoàn thành phải từ ngày bắt đầu trở đi.");
    }

    private static void checkInsideProject(Project project, Task task) {
        Validator.check(!task.getStartDate().isBefore(project.getStartDate())
                        && !task.getDueDate().isAfter(project.getEndDate()),
                "Công việc \"" + task.getTitle() + "\" phải nằm trong thời gian của dự án ("
                        + Formats.date(project.getStartDate()) + " - " + Formats.date(project.getEndDate()) + ").");
    }

    private void checkAssignee(Task task) {
        Validator.check(task.getAssigneeId() == null
                        || projectDao.isMember(task.getProjectId(), task.getAssigneeId()),
                "Người được giao phải là thành viên của dự án.");
    }

    /** Kiểm tra vòng phụ thuộc và thứ tự thời gian của toàn dự án sau khi sửa. */
    private int checkSchedule(Project project, Task changed, boolean cascade) {
        List<Task> tasks = taskDao.search(TaskFilter.ofProject(project.getId()), null);
        Map<Long, Set<Long>> dependencies = taskDao.findDependencies(project.getId());
        Set<Long> ids = new HashSet<>(tasks.stream().map(Task::getId).toList());
        dependencies.values().forEach(before -> Validator.check(ids.containsAll(before),
                "Công việc tiền nhiệm phải thuộc cùng dự án."));

        List<Task> moved = ScheduleCalculator.shiftSuccessors(tasks, dependencies);
        if (moved.isEmpty()) {
            return 0;
        }
        if (moved.contains(changed)) {
            throw new ValidationException("Công việc \"" + changed.getTitle()
                    + "\" phải bắt đầu sau khi các công việc tiền nhiệm kết thúc.");
        }
        if (!cascade) {
            throw new ValidationException("Lịch mới chồng lên " + moved.size() + " công việc phía sau (ví dụ \""
                    + moved.get(0).getTitle() + "\"). Hãy chọn \"Tự dời các công việc phía sau\" hoặc sửa lại ngày.");
        }
        for (Task task : moved) {
            checkInsideProject(project, task);
            taskDao.update(task);
        }
        return moved.size();
    }

    /**
     * Báo cáo tiến độ. Thành viên báo 100% thì công việc chuyển sang chờ duyệt; chỉ người quản lý mới
     * chuyển được sang hoàn thành.
     */
    public Task reportProgress(User actor, long taskId, int progress, String note) {
        Validator.check(progress >= 0 && progress <= 100, "Tiến độ phải từ 0 đến 100%.");
        String cleanNote = Validator.optionalText(note, "Ghi chú", 500);
        Outcome outcome = database.inTransaction(() -> {
            Task task = load(taskId);
            Project project = projectService.getVisible(actor, task.getProjectId());
            if (!AccessPolicy.canReportProgress(actor, project, task)) {
                throw new AccessDeniedException("Bạn chỉ được cập nhật công việc được giao cho mình.");
            }
            Validator.check(project.getStatus() == ProjectStatus.ACTIVE,
                    "Chỉ cập nhật được tiến độ khi dự án đang thực hiện.");
            boolean manager = AccessPolicy.canManage(actor, project);
            Validator.check(task.getStatus() != TaskStatus.DONE || manager,
                    "Công việc đã hoàn thành, chỉ người quản lý mới mở lại được.");
            checkPredecessorsDone(task);

            task.setProgress(progress);
            task.setStatus(statusFor(progress, manager));
            taskDao.update(task);
            logDao.insert(new ProgressLog(taskId, actor.getId(), progress, cleanNote));
            return new Outcome(task, project);
        });
        publishProgress(actor, outcome);
        return outcome.task();
    }

    private record Outcome(Task task, Project project) {
    }

    static TaskStatus statusFor(int progress, boolean manager) {
        if (progress == 0) {
            return TaskStatus.TODO;
        }
        if (progress < 100) {
            return TaskStatus.IN_PROGRESS;
        }
        return manager ? TaskStatus.DONE : TaskStatus.REVIEW;
    }

    private void checkPredecessorsDone(Task task) {
        Set<Long> before = taskDao.findDependencies(task.getProjectId()).getOrDefault(task.getId(), Set.of());
        List<String> unfinished = new ArrayList<>();
        for (Long id : before) {
            Task predecessor = load(id);
            if (predecessor.getStatus() != TaskStatus.DONE) {
                unfinished.add("\"" + predecessor.getTitle() + "\"");
            }
        }
        Validator.check(unfinished.isEmpty(),
                "Chưa thể bắt đầu vì công việc tiền nhiệm chưa hoàn thành: " + String.join(", ", unfinished) + ".");
    }

    private void publishProgress(User actor, Outcome outcome) {
        Task task = outcome.task();
        events.publish(AppEvent.dataChanged(task.getProjectId(), actor.getFullName()));
        Set<Long> recipients = new HashSet<>();
        String content;
        if (task.getStatus() == TaskStatus.REVIEW) {
            recipients.add(outcome.project().getManagerId());
            content = "Công việc \"" + task.getTitle() + "\" đang chờ bạn duyệt";
        } else {
            if (task.getAssigneeId() != null) {
                recipients.add(task.getAssigneeId());
            }
            content = "Công việc \"" + task.getTitle() + "\" vừa được cập nhật: " + task.getProgress() + "%";
        }
        recipients.remove(actor.getId());
        if (!recipients.isEmpty()) {
            events.publish(AppEvent.notification(task.getProjectId(), actor.getFullName(), content, recipients));
        }
    }

    public void delete(User actor, long taskId) {
        Task task = load(taskId);
        AccessPolicy.requireManage(actor, projectService.getVisible(actor, task.getProjectId()));
        taskDao.delete(taskId);
        events.publish(AppEvent.dataChanged(task.getProjectId(), actor.getFullName()));
    }

    /** Thêm nhiều công việc cùng lúc (nhập từ tệp). Một công việc sai thì không công việc nào được lưu. */
    public int importAll(User actor, long projectId, List<Task> tasks) {
        Project project = projectService.getVisible(actor, projectId);
        AccessPolicy.requireManage(actor, project);
        database.inTransaction(() -> {
            for (Task task : tasks) {
                task.setProjectId(projectId);
                validate(task);
                checkInsideProject(project, task);
                checkAssignee(task);
                taskDao.insert(task);
            }
        });
        events.publish(AppEvent.dataChanged(projectId, actor.getFullName()));
        return tasks.size();
    }

    /** Công việc chưa xong, đã quá hạn hoặc đến hạn trong {@code days} ngày tới. */
    public List<Task> findDueSoon(User actor, int days) {
        LocalDate limit = LocalDate.now().plusDays(days);
        return search(actor, TaskFilter.all()).stream()
                .filter(task -> task.getStatus() != TaskStatus.DONE && !task.getDueDate().isAfter(limit))
                .sorted((a, b) -> a.getDueDate().compareTo(b.getDueDate()))
                .toList();
    }

    private Task load(long taskId) {
        return taskDao.findById(taskId)
                .orElseThrow(() -> new ValidationException("Công việc không còn tồn tại."));
    }
}
