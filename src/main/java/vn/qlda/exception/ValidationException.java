package vn.qlda.exception;

import java.io.Serial;

/** Dữ liệu nhập vào vi phạm quy tắc nghiệp vụ. */
public class ValidationException extends AppException {

    @Serial
    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message);
    }

    public ValidationException(String message, Throwable cause) {
        super(message, cause);
    }
}
