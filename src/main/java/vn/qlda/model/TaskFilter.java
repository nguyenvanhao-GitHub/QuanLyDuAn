package vn.qlda.model;

/**
 * Điều kiện lọc công việc. Trường nào bằng {@code null} (hoặc {@code false}) thì không áp dụng.
 */
public record TaskFilter(Long projectId, Long assigneeId, TaskStatus status, String keyword, boolean overdueOnly) {

    public static TaskFilter ofProject(Long projectId) {
        return new TaskFilter(projectId, null, null, null, false);
    }

    public static TaskFilter all() {
        return new TaskFilter(null, null, null, null, false);
    }
}
