package vn.qlda.dao;

import vn.qlda.model.BackupData;

/** Đọc và ghi toàn bộ dữ liệu nghiệp vụ phục vụ sao lưu, khôi phục. */
public interface BackupDao {

    BackupData exportAll();

    /** Xóa dữ liệu hiện có rồi nạp lại từ bản sao lưu. Phải được gọi trong một giao dịch. */
    void importAll(BackupData data);
}
