package vn.qlda.controller;

import java.util.Arrays;
import java.util.function.Consumer;

import vn.qlda.concurrent.BackgroundExecutor;
import vn.qlda.service.AuthService;
import vn.qlda.service.UserSession;

/** Điều khiển màn hình đăng nhập. */
public class LoginController extends BaseController {

    private final AuthService authService;

    public LoginController(BackgroundExecutor background, AuthService authService) {
        super(background, null);
        this.authService = authService;
    }

    public void login(String username, char[] password, Consumer<UserSession> onSuccess, Consumer<String> onError) {
        run(() -> {
            try {
                return authService.login(username, password);
            } finally {
                Arrays.fill(password, '\0'); // không để mật khẩu nằm lại trong bộ nhớ
            }
        }, onSuccess, onError);
    }
}
