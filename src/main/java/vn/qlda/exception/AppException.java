package vn.qlda.exception;

import java.io.Serial;

/**
 * Gốc của cây ngoại lệ trong ứng dụng. Thông điệp luôn viết cho người dùng cuối đọc;
 * chi tiết kỹ thuật nằm ở {@link #getCause()} và được ghi vào nhật ký.
 */
public class AppException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
