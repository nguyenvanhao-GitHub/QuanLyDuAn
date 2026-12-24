package vn.qlda.exception;

import java.io.Serial;

/** Đăng nhập thất bại hoặc phiên làm việc không hợp lệ. */
public class AuthenticationException extends AppException {

    @Serial
    private static final long serialVersionUID = 1L;

    public AuthenticationException(String message) {
        super(message);
    }

    public AuthenticationException(String message, Throwable cause) {
        super(message, cause);
    }
}
