package vn.qlda.exception;

import java.io.Serial;

/** Bản ghi đã bị người khác thay đổi sau khi được đọc lên (khóa lạc quan). */
public class ConcurrentUpdateException extends AppException {

    @Serial
    private static final long serialVersionUID = 1L;

    public ConcurrentUpdateException(String message) {
        super(message);
    }

    public ConcurrentUpdateException(String message, Throwable cause) {
        super(message, cause);
    }
}
