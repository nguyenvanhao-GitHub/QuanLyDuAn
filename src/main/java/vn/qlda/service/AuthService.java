package vn.qlda.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import vn.qlda.dao.SessionDao;
import vn.qlda.dao.UserDao;
import vn.qlda.exception.AppException;
import vn.qlda.exception.AuthenticationException;
import vn.qlda.model.User;

/** Đăng nhập, đăng xuất, đổi mật khẩu và kiểm tra mã phiên. */
public class AuthService {

    static final int MAX_FAILURES = 5;
    private static final long LOCK_SECONDS = 60;
    private static final long SESSION_HOURS = 12;
    private static final int TOKEN_BYTES = 32;

    private final UserDao userDao;
    private final SessionDao sessionDao;
    private final PasswordHasher hasher;
    private final SecureRandom random = new SecureRandom();
    private final Map<String, Failures> failures = new ConcurrentHashMap<>();

    private record Failures(int count, LocalDateTime last) {
    }

    public AuthService(UserDao userDao, SessionDao sessionDao, PasswordHasher hasher) {
        this.userDao = userDao;
        this.sessionDao = sessionDao;
        this.hasher = hasher;
    }

    public UserSession login(String username, char[] password) {
        String key = username == null ? "" : username.trim().toLowerCase();
        ensureNotLocked(key);
        Optional<User> found = userDao.findByUsername(key);
        if (found.isEmpty() || !hasher.matches(password, found.get().getPasswordHash())) {
            failures.merge(key, new Failures(1, LocalDateTime.now()),
                    (old, fresh) -> new Failures(old.count() + 1, fresh.last()));
            throw new AuthenticationException("Sai tên đăng nhập hoặc mật khẩu.");
        }
        User user = found.get();
        if (!user.isActive()) {
            throw new AuthenticationException("Tài khoản đã bị khóa. Hãy liên hệ quản trị viên.");
        }
        failures.remove(key);
        return new UserSession(user, openSession(user));
    }

    private void ensureNotLocked(String key) {
        Failures state = failures.get(key);
        if (state == null || state.count() < MAX_FAILURES) {
            return;
        }
        if (state.last().plusSeconds(LOCK_SECONDS).isAfter(LocalDateTime.now())) {
            throw new AuthenticationException(
                    "Đã nhập sai " + MAX_FAILURES + " lần. Hãy thử lại sau " + LOCK_SECONDS + " giây.");
        }
        failures.remove(key);
    }

    private String openSession(User user) {
        byte[] bytes = new byte[TOKEN_BYTES];
        random.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        LocalDateTime now = LocalDateTime.now().withNano(0);
        sessionDao.deleteExpired(now);
        sessionDao.insert(sha256(token), user.getId(), now.plusHours(SESSION_HOURS));
        return token;
    }

    public void logout(UserSession session) {
        sessionDao.delete(sha256(session.token()));
    }

    /** Máy chủ Socket dùng phương thức này để biết ai đang kết nối. */
    public Optional<User> authenticate(String token) {
        return sessionDao.findUserId(sha256(token), LocalDateTime.now())
                .flatMap(userDao::findById)
                .filter(User::isActive);
    }

    public void changePassword(User actor, char[] oldPassword, char[] newPassword) {
        User stored = userDao.findById(actor.getId())
                .orElseThrow(() -> new AuthenticationException("Tài khoản không còn tồn tại."));
        if (!hasher.matches(oldPassword, stored.getPasswordHash())) {
            throw new AuthenticationException("Mật khẩu hiện tại không đúng.");
        }
        UserService.checkPassword(newPassword);
        userDao.updatePassword(stored.getId(), hasher.hash(newPassword));
    }

    private static String sha256(String text) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new AppException("Máy ảo Java không hỗ trợ SHA-256", e);
        }
    }
}
