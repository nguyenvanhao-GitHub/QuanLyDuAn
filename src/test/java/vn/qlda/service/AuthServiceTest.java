package vn.qlda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import vn.qlda.TestEnv;
import vn.qlda.exception.AccessDeniedException;
import vn.qlda.exception.AuthenticationException;
import vn.qlda.exception.ValidationException;
import vn.qlda.model.Role;
import vn.qlda.model.User;

class AuthServiceTest {

    @TempDir
    Path temp;
    private TestEnv env;
    private AuthService auth;

    @BeforeEach
    void setUp() {
        env = new TestEnv(temp);
        auth = env.context.authService();
    }

    @AfterEach
    void tearDown() {
        env.close();
    }

    @Test
    @DisplayName("Đăng nhập đúng cấp mã phiên dùng được, đăng xuất thì mã hết hiệu lực")
    void tokenLivesUntilLogout() {
        UserSession session = auth.login("ThanhVien", "matkhau1".toCharArray());
        assertEquals(env.member, auth.authenticate(session.token()).orElseThrow());
        auth.logout(session);
        assertTrue(auth.authenticate(session.token()).isEmpty());
        assertTrue(auth.authenticate("mã bịa").isEmpty());
    }

    @Test
    @DisplayName("Chuỗi tấn công SQL Injection không đăng nhập được")
    void rejectsSqlInjection() {
        assertThrows(AuthenticationException.class,
                () -> auth.login("admin' OR '1'='1", "x' OR '1'='1".toCharArray()));
        assertThrows(AuthenticationException.class, () -> auth.login("admin'--", "".toCharArray()));
    }

    @Test
    @DisplayName("Sai 5 lần liên tiếp thì tạm khóa dù lần sau nhập đúng")
    void locksAfterRepeatedFailures() {
        for (int i = 0; i < AuthService.MAX_FAILURES; i++) {
            assertThrows(AuthenticationException.class, () -> auth.login("thanhvien", "sai".toCharArray()));
        }
        AuthenticationException locked = assertThrows(AuthenticationException.class,
                () -> auth.login("thanhvien", "matkhau1".toCharArray()));
        assertTrue(locked.getMessage().contains("thử lại sau"));
    }

    @Test
    @DisplayName("Đổi mật khẩu cần đúng mật khẩu cũ")
    void changesPassword() {
        assertThrows(AuthenticationException.class,
                () -> auth.changePassword(env.member, "sai".toCharArray(), "moi12345".toCharArray()));
        auth.changePassword(env.member, "matkhau1".toCharArray(), "moi12345".toCharArray());
        assertEquals(env.member, auth.login("thanhvien", "moi12345".toCharArray()).user());
    }

    @Test
    @DisplayName("Chỉ quản trị viên quản lý được tài khoản; không thể khóa quản trị viên cuối cùng")
    void protectsUserManagement() {
        UserService users = env.context.userService();
        assertThrows(AccessDeniedException.class, () -> users.findAll(env.manager));
        assertThrows(ValidationException.class, () -> users.create(env.admin,
                new User("thanhvien", "Trùng tên", null, Role.MEMBER), "123456".toCharArray()));
        env.admin.setActive(false);
        assertThrows(ValidationException.class, () -> users.update(env.admin, env.admin));
        assertEquals("admin", auth.login("admin", "admin123".toCharArray()).user().getUsername());
    }
}
