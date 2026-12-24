package vn.qlda.controller;

import java.util.concurrent.Callable;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import vn.qlda.concurrent.BackgroundExecutor;
import vn.qlda.exception.AppException;
import vn.qlda.exception.DataAccessException;
import vn.qlda.model.User;

/**
 * Lớp cha của các bộ điều khiển: nhận yêu cầu từ giao diện, gọi tầng nghiệp vụ ở luồng nền rồi trả kết quả
 * (hoặc thông báo lỗi dễ hiểu) về luồng giao diện.
 */
public abstract class BaseController {

    private static final Logger LOG = Logger.getLogger(BaseController.class.getName());

    private final BackgroundExecutor background;
    protected final User actor;

    protected BaseController(BackgroundExecutor background, User actor) {
        this.background = background;
        this.actor = actor;
    }

    public User actor() {
        return actor;
    }

    protected <T> void run(Callable<T> work, Consumer<T> onSuccess, Consumer<String> onError) {
        background.submit(work, onSuccess, error -> onError.accept(messageOf(error)));
    }

    /** Ngoại lệ của ứng dụng đã có thông điệp cho người dùng; lỗi lạ thì giấu chi tiết và ghi nhật ký. */
    static String messageOf(Exception error) {
        if (error instanceof DataAccessException) {
            LOG.log(Level.WARNING, "Lỗi truy cập dữ liệu", error);
        }
        if (error instanceof AppException) {
            return error.getMessage();
        }
        LOG.log(Level.SEVERE, "Lỗi ngoài dự kiến", error);
        return "Đã xảy ra lỗi ngoài dự kiến. Chi tiết được ghi trong thư mục logs.";
    }
}
