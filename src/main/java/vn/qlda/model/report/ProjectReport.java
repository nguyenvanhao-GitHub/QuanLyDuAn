package vn.qlda.model.report;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import vn.qlda.model.Project;
import vn.qlda.model.Task;
import vn.qlda.model.TaskStatus;

/** Số liệu báo cáo của một dự án tại một ngày. */
public record ProjectReport(LocalDate date, Project project, List<Task> tasks,
                            Map<TaskStatus, Long> countByStatus, List<MemberStats> members,
                            double plannedProgress, double actualProgress, long overdueCount) {

    /** Khối lượng công việc của một thành viên. */
    public record MemberStats(String name, long total, long done, long overdue, double averageProgress) {
    }

    /** Đánh giá sức khỏe tiến độ. */
    public enum Health {
        NOT_STARTED("Chưa đến lịch"),
        ON_TRACK("Đúng tiến độ"),
        AT_RISK("Có nguy cơ chậm"),
        LATE("Chậm tiến độ");

        private final String label;

        Health(String label) {
            this.label = label;
        }

        public String getLabel() {
            return label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Chỉ số tiến độ = tiến độ thực tế / tiến độ theo kế hoạch. Từ 1 trở lên là đúng hoặc vượt kế hoạch. */
    public double scheduleIndex() {
        return plannedProgress <= 0 ? 1 : actualProgress / plannedProgress;
    }

    public Health health() {
        if (plannedProgress <= 0) {
            return Health.NOT_STARTED;
        }
        double index = scheduleIndex();
        if (index >= 0.95) {
            return Health.ON_TRACK;
        }
        return index >= 0.8 ? Health.AT_RISK : Health.LATE;
    }
}
