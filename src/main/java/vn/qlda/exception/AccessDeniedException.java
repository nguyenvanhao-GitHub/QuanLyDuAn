package vn.qlda.exception;

import java.io.Serial;

/** Người dùng không có quyền thực hiện thao tác. */
public class AccessDeniedException extends AppException {

    @Serial
    private static final long serialVersionUID = 1L;

    public AccessDeniedException(String message) {
        super(message);
    }

    public AccessDeniedException(String message, Throwable cause) {
        super(message, cause);
    }
}
