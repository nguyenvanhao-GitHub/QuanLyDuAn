package vn.qlda.exception;

import java.io.Serial;

/** Lỗi khi làm việc với cơ sở dữ liệu. */
public class DataAccessException extends AppException {

    @Serial
    private static final long serialVersionUID = 1L;

    public DataAccessException(String message) {
        super(message);
    }

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }
}
