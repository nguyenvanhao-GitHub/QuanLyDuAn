package vn.qlda.model.report;

import java.util.List;
import java.util.Map;

import vn.qlda.model.ProgressLog;
import vn.qlda.model.Task;
import vn.qlda.model.TaskStatus;

/** Toàn bộ số liệu của màn hình tổng quan, được tính một lần ở luồng nền. */
public record DashboardData(long activeProjects, long openTasks, long overdueTasks, long reviewTasks,
                            Map<TaskStatus, Long> countByStatus, List<ProjectReport> projects,
                            List<Task> dueSoon, List<ProgressLog> recentLogs) {
}
