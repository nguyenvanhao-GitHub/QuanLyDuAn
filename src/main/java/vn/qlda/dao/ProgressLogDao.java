package vn.qlda.dao;

import java.util.List;

import vn.qlda.model.ProgressLog;

/** Truy cập bảng {@code progress_logs} (chỉ thêm và đọc). */
public interface ProgressLogDao {

    ProgressLog insert(ProgressLog log);

    List<ProgressLog> findByTask(long taskId);

    /** Các cập nhật mới nhất trong những dự án mà người dùng nhìn thấy (null: tất cả). */
    List<ProgressLog> findRecent(Long visibleToUserId, int limit);
}
