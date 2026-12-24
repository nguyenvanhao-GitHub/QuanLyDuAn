package vn.qlda.service;

import java.util.List;
import java.util.regex.Pattern;

import vn.qlda.dao.UserDao;
import vn.qlda.db.Database;
import vn.qlda.exception.ValidationException;
import vn.qlda.model.User;

/** Quản lý tài khoản người dùng. */
public class UserService {

    private static final Pattern USERNAME = Pattern.compile("[a-z0-9._]{3,50}");
    private static final int MIN_PASSWORD = 6;

    private final Database database;
    private final UserDao userDao;
    private final PasswordHasher hasher;

    public UserService(Database database, UserDao userDao, PasswordHasher hasher) {
        this.database = database;
        this.userDao = userDao;
        this.hasher = hasher;
    }

    public List<User> findAll(User actor) {
        AccessPolicy.requireAdmin(actor);
        return userDao.findAll();
    }

    /** Danh sách tài khoản đang hoạt động, dùng để chọn thành viên dự án. */
    public List<User> findActive() {
        return userDao.findAll().stream().filter(User::isActive).toList();
    }

    public User create(User actor, User user, char[] password) {
        AccessPolicy.requireAdmin(actor);
        String username = user.getUsername() == null ? "" : user.getUsername().trim().toLowerCase();
        Validator.check(USERNAME.matcher(username).matches(),
                "Tên đăng nhập dài từ 3 đến 50 ký tự, chỉ gồm chữ thường không dấu, chữ số, dấu chấm và gạch dưới.");
        checkPassword(password);
        user.setUsername(username);
        normalize(user);
        return database.inTransaction(() -> {
            if (userDao.findByUsername(username).isPresent()) {
                throw new ValidationException("Tên đăng nhập \"" + username + "\" đã được dùng.");
            }
            user.setPasswordHash(hasher.hash(password));
            return userDao.insert(user);
        });
    }

    public void update(User actor, User user) {
        AccessPolicy.requireAdmin(actor);
        normalize(user);
        database.inTransaction(() -> {
            userDao.update(user);
            if (userDao.countActiveAdmins() == 0) {
                throw new ValidationException("Hệ thống phải còn ít nhất một quản trị viên hoạt động.");
            }
        });
    }

    public void resetPassword(User actor, long userId, char[] newPassword) {
        AccessPolicy.requireAdmin(actor);
        checkPassword(newPassword);
        userDao.updatePassword(userId, hasher.hash(newPassword));
    }

    static void checkPassword(char[] password) {
        Validator.check(password != null && password.length >= MIN_PASSWORD,
                "Mật khẩu phải có ít nhất " + MIN_PASSWORD + " ký tự.");
    }

    private static void normalize(User user) {
        user.setFullName(Validator.requireText(user.getFullName(), "Họ tên", 100));
        user.setEmail(Validator.optionalEmail(user.getEmail()));
        Validator.check(user.getRole() != null, "Hãy chọn vai trò.");
    }
}
