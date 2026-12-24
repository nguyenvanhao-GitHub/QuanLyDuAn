package vn.qlda.controller;

import java.util.List;
import java.util.function.Consumer;

import vn.qlda.concurrent.BackgroundExecutor;
import vn.qlda.model.User;
import vn.qlda.service.AuthService;
import vn.qlda.service.UserService;

/** Điều khiển màn hình người dùng và đổi mật khẩu. */
public class UserController extends BaseController {

    private final UserService userService;
    private final AuthService authService;

    public UserController(BackgroundExecutor background, User actor, UserService userService,
                          AuthService authService) {
        super(background, actor);
        this.userService = userService;
        this.authService = authService;
    }

    public void loadUsers(Consumer<List<User>> onSuccess, Consumer<String> onError) {
        run(() -> userService.findAll(actor), onSuccess, onError);
    }

    /** Tạo mới, hoặc cập nhật và (nếu có nhập) đặt lại mật khẩu. */
    public void save(User user, char[] password, Runnable onSuccess, Consumer<String> onError) {
        run(() -> {
            if (user.isNew()) {
                userService.create(actor, user, password);
            } else {
                userService.update(actor, user);
                if (password.length > 0) {
                    userService.resetPassword(actor, user.getId(), password);
                }
            }
            return null;
        }, ignored -> onSuccess.run(), onError);
    }

    public void changePassword(char[] oldPassword, char[] newPassword, Runnable onSuccess, Consumer<String> onError) {
        run(() -> {
            authService.changePassword(actor, oldPassword, newPassword);
            return null;
        }, ignored -> onSuccess.run(), onError);
    }
}
