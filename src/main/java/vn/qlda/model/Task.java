package vn.qlda.model;

import java.io.Serial;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

/** Công việc thuộc một dự án, được giao cho nhiều nhất một thành viên. */
public class Task extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long projectId;
    private String projectCode;
    private String title;
    private String description;
    private Long assigneeId;
    private String assigneeName;
    private Priority priority = Priority.MEDIUM;
    private TaskStatus status = TaskStatus.TODO;
    private LocalDate startDate;
    private LocalDate dueDate;
    private int progress;
    private int version;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** Số ngày thực hiện, tính cả ngày bắt đầu và ngày kết thúc. */
    public long getDurationDays() {
        return ChronoUnit.DAYS.between(startDate, dueDate) + 1;
    }

    public boolean isOverdue(LocalDate today) {
        return status != TaskStatus.DONE && dueDate.isBefore(today);
    }

    /** Phần trăm đáng lẽ phải đạt được đến hết ngày {@code today} nếu làm đều theo kế hoạch. */
    public double plannedProgress(LocalDate today) {
        if (today.isBefore(startDate)) {
            return 0;
        }
        if (!today.isBefore(dueDate)) {
            return 100;
        }
        long elapsed = ChronoUnit.DAYS.between(startDate, today) + 1;
        return elapsed * 100.0 / getDurationDays();
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    /** Mã dự án, lấy kèm khi truy vấn. */
    public String getProjectCode() {
        return projectCode;
    }

    public void setProjectCode(String projectCode) {
        this.projectCode = projectCode;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public Long getAssigneeId() {
        return assigneeId;
    }

    public void setAssigneeId(Long assigneeId) {
        this.assigneeId = assigneeId;
    }

    /** Tên người thực hiện, lấy kèm khi truy vấn. */
    public String getAssigneeName() {
        return assigneeName;
    }

    public void setAssigneeName(String assigneeName) {
        this.assigneeName = assigneeName;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public void setStatus(TaskStatus status) {
        this.status = status;
    }

    public LocalDate getStartDate() {
        return startDate;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public void setDueDate(LocalDate dueDate) {
        this.dueDate = dueDate;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    /** Số phiên bản dùng cho khóa lạc quan (optimistic locking). */
    public int getVersion() {
        return version;
    }

    public void setVersion(int version) {
        this.version = version;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }

    public void setUpdatedAt(LocalDateTime updatedAt) {
        this.updatedAt = updatedAt;
    }

    @Override
    public String toString() {
        return title;
    }
}
