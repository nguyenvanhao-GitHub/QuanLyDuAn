package vn.qlda.model;

import java.io.Serial;
import java.time.LocalDateTime;

/** Một lần cập nhật tiến độ. Chỉ thêm, không sửa, để giữ nguyên lịch sử. */
public class ProgressLog extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long taskId;
    private String taskTitle;
    private Long userId;
    private String userName;
    private int progress;
    private String note;
    private LocalDateTime createdAt;

    public ProgressLog() {
    }

    public ProgressLog(Long taskId, Long userId, int progress, String note) {
        this.taskId = taskId;
        this.userId = userId;
        this.progress = progress;
        this.note = note;
        this.createdAt = LocalDateTime.now().withNano(0);
    }

    public Long getTaskId() {
        return taskId;
    }

    public void setTaskId(Long taskId) {
        this.taskId = taskId;
    }

    public String getTaskTitle() {
        return taskTitle;
    }

    public void setTaskTitle(String taskTitle) {
        this.taskTitle = taskTitle;
    }

    public Long getUserId() {
        return userId;
    }

    public void setUserId(Long userId) {
        this.userId = userId;
    }

    public String getUserName() {
        return userName;
    }

    public void setUserName(String userName) {
        this.userName = userName;
    }

    public int getProgress() {
        return progress;
    }

    public void setProgress(int progress) {
        this.progress = progress;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
