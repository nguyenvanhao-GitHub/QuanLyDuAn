package vn.qlda.exception;

import java.io.IOException;
import java.io.Serial;

/** Dữ liệu nhận qua Socket không đúng giao thức. Là ngoại lệ kiểm tra để nơi gọi buộc phải xử lý. */
public class ProtocolException extends IOException {

    @Serial
    private static final long serialVersionUID = 1L;

    public ProtocolException(String message) {
        super(message);
    }
}
