package vn.qlda.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/** Ảnh chụp toàn bộ dữ liệu nghiệp vụ, được ghi ra tệp bằng cơ chế tuần tự hóa của Java. */
public record BackupData(LocalDateTime createdAt,
                         List<User> users,
                         List<Project> projects,
                         List<Link> projectMembers,
                         List<Task> tasks,
                         List<Link> taskDependencies,
                         List<ProgressLog> progressLogs,
                         List<ChatMessage> messages) implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Một dòng của bảng liên kết nhiều - nhiều. */
    public record Link(long leftId, long rightId) implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
    }

    public int totalRows() {
        return users.size() + projects.size() + projectMembers.size() + tasks.size()
                + taskDependencies.size() + progressLogs.size() + messages.size();
    }
}
