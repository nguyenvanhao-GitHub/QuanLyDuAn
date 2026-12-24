package vn.qlda.exception;

import java.io.Serial;

/** Không sao lưu hoặc khôi phục được dữ liệu. */
public class BackupException extends AppException {

    @Serial
    private static final long serialVersionUID = 1L;

    public BackupException(String message) {
        super(message);
    }

    public BackupException(String message, Throwable cause) {
        super(message, cause);
    }
}
