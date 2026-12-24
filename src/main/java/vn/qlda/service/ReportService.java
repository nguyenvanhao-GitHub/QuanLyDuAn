package vn.qlda.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.ToDoubleFunction;
import java.util.stream.Collectors;

import vn.qlda.model.Project;
import vn.qlda.model.ProjectStatus;
import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;
import vn.qlda.model.TaskStatus;
import vn.qlda.model.User;
import vn.qlda.model.report.DashboardData;
import vn.qlda.model.report.ProjectReport;
import vn.qlda.model.report.ProjectReport.MemberStats;

/** Tổng hợp số liệu cho báo cáo và màn hình tổng quan. */
public class ReportService {

    private static final int DUE_SOON_DAYS = 7;
    private static final int RECENT_LOGS = 8;
    private static final String UNASSIGNED = "(chưa phân công)";

    private final ProjectService projectService;
    private final TaskService taskService;

    public ReportService(ProjectService projectService, TaskService taskService) {
        this.projectService = projectService;
        this.taskService = taskService;
    }

    public ProjectReport projectReport(User actor, long projectId) {
        Project project = projectService.getVisible(actor, projectId);
        return build(project, taskService.search(actor, TaskFilter.ofProject(projectId)), LocalDate.now());
    }

    public DashboardData dashboard(User actor) {
        LocalDate today = LocalDate.now();
        List<Project> projects = projectService.findAll(actor);
        List<Task> tasks = taskService.search(actor, TaskFilter.all());
        Map<Long, List<Task>> byProject = tasks.stream().collect(Collectors.groupingBy(Task::getProjectId));
        List<ProjectReport> reports = projects.stream()
                .filter(project -> project.getStatus() == ProjectStatus.ACTIVE)
                .map(project -> build(project, byProject.getOrDefault(project.getId(), List.of()), today))
                .toList();
        return new DashboardData(
                reports.size(),
                tasks.stream().filter(task -> task.getStatus() != TaskStatus.DONE).count(),
                tasks.stream().filter(task -> task.isOverdue(today)).count(),
                tasks.stream().filter(task -> task.getStatus() == TaskStatus.REVIEW).count(),
                countByStatus(tasks), reports,
                taskService.findDueSoon(actor, DUE_SOON_DAYS),
                taskService.findRecentLogs(actor, RECENT_LOGS));
    }

    static ProjectReport build(Project project, List<Task> tasks, LocalDate today) {
        return new ProjectReport(today, project, tasks, countByStatus(tasks), memberStats(tasks, today),
                weightedAverage(tasks, task -> task.plannedProgress(today)),
                weightedAverage(tasks, Task::getProgress),
                tasks.stream().filter(task -> task.isOverdue(today)).count());
    }

    /** Trung bình có trọng số là số ngày thực hiện: việc dài ngày ảnh hưởng nhiều hơn việc ngắn ngày. */
    private static double weightedAverage(List<Task> tasks, ToDoubleFunction<Task> value) {
        long totalDays = tasks.stream().mapToLong(Task::getDurationDays).sum();
        if (totalDays == 0) {
            return 0;
        }
        return tasks.stream().mapToDouble(t -> value.applyAsDouble(t) * t.getDurationDays()).sum() / totalDays;
    }

    private static Map<TaskStatus, Long> countByStatus(List<Task> tasks) {
        Map<TaskStatus, Long> counts = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) {
            counts.put(status, 0L);
        }
        tasks.forEach(task -> counts.merge(task.getStatus(), 1L, Long::sum));
        return counts;
    }

    private static List<MemberStats> memberStats(List<Task> tasks, LocalDate today) {
        Map<String, List<Task>> byMember = tasks.stream().collect(Collectors.groupingBy(
                task -> task.getAssigneeName() == null ? UNASSIGNED : task.getAssigneeName(),
                TreeMap::new, Collectors.toList()));
        List<MemberStats> result = new ArrayList<>();
        byMember.forEach((name, own) -> result.add(new MemberStats(name, own.size(),
                own.stream().filter(task -> task.getStatus() == TaskStatus.DONE).count(),
                own.stream().filter(task -> task.isOverdue(today)).count(),
                own.stream().mapToInt(Task::getProgress).average().orElse(0))));
        return result;
    }
}
