package vn.qlda.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class PasswordHasherTest {

    private final PasswordHasher hasher = new PasswordHasher(1_000);

    @Test
    @DisplayName("Đúng mật khẩu thì khớp, sai thì không")
    void matchesOnlyCorrectPassword() {
        String stored = hasher.hash("Mật khẩu 1".toCharArray());
        assertTrue(hasher.matches("Mật khẩu 1".toCharArray(), stored));
        assertFalse(hasher.matches("mật khẩu 1".toCharArray(), stored));
        assertFalse(hasher.matches("x".toCharArray(), "chuỗi hỏng"));
    }

    @Test
    @DisplayName("Cùng mật khẩu nhưng muối khác nhau nên giá trị băm khác nhau")
    void usesRandomSalt() {
        assertNotEquals(hasher.hash("abc123".toCharArray()), hasher.hash("abc123".toCharArray()));
    }
}
