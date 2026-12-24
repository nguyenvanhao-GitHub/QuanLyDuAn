package vn.qlda.controller;

import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import vn.qlda.concurrent.BackgroundExecutor;
import vn.qlda.io.TaskCsvReader;
import vn.qlda.model.ProgressLog;
import vn.qlda.model.Project;
import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;
import vn.qlda.model.User;
import vn.qlda.service.AccessPolicy;
import vn.qlda.service.ProjectService;
import vn.qlda.service.ScheduleCalculator;
import vn.qlda.service.TaskService;

/** Điều khiển các màn hình công việc, kế hoạch và cập nhật tiến độ. */
public class TaskController extends BaseController {

    /** Dữ liệu cần để mở hộp thoại công việc. */
    public record FormData(List<User> members, List<Task> projectTasks, Set<Long> predecessorIds) {
    }

    /** Dữ liệu vẽ biểu đồ Gantt. */
    public record Plan(List<Task> tasks, Map<Long, Set<Long>> dependencies, Set<Long> critical) {
    }

    private final TaskService taskService;
    private final ProjectService projectService;

    public TaskController(BackgroundExecutor background, User actor, TaskService taskService,
                          ProjectService projectService) {
        super(background, actor);
        this.taskService = taskService;
        this.projectService = projectService;
    }

    public boolean canReport(Project project, Task task) {
        return AccessPolicy.canReportProgress(actor, project, task);
    }

    public void search(TaskFilter filter, Consumer<List<Task>> onSuccess, Consumer<String> onError) {
        run(() -> taskService.search(actor, filter), onSuccess, onError);
    }

    public void loadForm(Task task, Consumer<FormData> onSuccess, Consumer<String> onError) {
        run(() -> {
            long projectId = task.getProjectId();
            Set<Long> before = task.isNew() ? Set.of()
                    : taskService.findDependencies(actor, projectId).getOrDefault(task.getId(), Set.of());
            return new FormData(projectService.findMembers(actor, projectId),
                    taskService.search(actor, TaskFilter.ofProject(projectId)), before);
        }, onSuccess, onError);
    }

    public void loadPlan(long projectId, Consumer<Plan> onSuccess, Consumer<String> onError) {
        run(() -> {
            List<Task> tasks = taskService.search(actor, TaskFilter.ofProject(projectId));
            Map<Long, Set<Long>> dependencies = taskService.findDependencies(actor, projectId);
            return new Plan(tasks, dependencies, ScheduleCalculator.criticalPath(tasks, dependencies));
        }, onSuccess, onError);
    }

    public void loadHistory(Task task, Consumer<List<ProgressLog>> onSuccess, Consumer<String> onError) {
        run(() -> taskService.findHistory(actor, task.getId()), onSuccess, onError);
    }

    public void save(Task task, Collection<Long> predecessorIds, boolean cascade, Consumer<Integer> onSuccess,
                     Consumer<String> onError) {
        run(() -> taskService.save(actor, task, predecessorIds, cascade), onSuccess, onError);
    }

    public void reportProgress(Task task, int progress, String note, Consumer<Task> onSuccess,
                               Consumer<String> onError) {
        run(() -> taskService.reportProgress(actor, task.getId(), progress, note), onSuccess, onError);
    }

    public void delete(Task task, Runnable onSuccess, Consumer<String> onError) {
        run(() -> {
            taskService.delete(actor, task.getId());
            return null;
        }, ignored -> onSuccess.run(), onError);
    }

    /** Đọc tệp CSV; chỉ lưu khi mọi dòng đều hợp lệ. */
    public void importCsv(long projectId, Path file, Consumer<TaskCsvReader.Result> onDone,
                          Consumer<String> onError) {
        run(() -> {
            Map<String, Long> members = new HashMap<>();
            projectService.findMembers(actor, projectId)
                    .forEach(member -> members.put(member.getUsername(), member.getId()));
            TaskCsvReader.Result result = new TaskCsvReader(members).read(file);
            if (result.errors().isEmpty() && !result.tasks().isEmpty()) {
                taskService.importAll(actor, projectId, result.tasks());
            }
            return result;
        }, onDone, onError);
    }

    public void writeTemplate(Project project, Path file, Runnable onSuccess, Consumer<String> onError) {
        run(() -> {
            TaskCsvReader.writeTemplate(file, actor.getUsername(), project.getStartDate());
            return null;
        }, ignored -> onSuccess.run(), onError);
    }
}
