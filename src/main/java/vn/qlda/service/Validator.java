package vn.qlda.service;

import java.util.regex.Pattern;

import vn.qlda.exception.ValidationException;

/** Các phép kiểm tra dữ liệu nhập dùng chung. */
final class Validator {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");

    private Validator() {
    }

    static String requireText(String value, String field, int maxLength) {
        String text = value == null ? "" : value.trim();
        if (text.isEmpty()) {
            throw new ValidationException(field + " không được để trống.");
        }
        return limit(text, field, maxLength);
    }

    static String optionalText(String value, String field, int maxLength) {
        return value == null || value.isBlank() ? null : limit(value.trim(), field, maxLength);
    }

    static String optionalEmail(String value) {
        String email = optionalText(value, "Email", 120);
        if (email != null && !EMAIL.matcher(email).matches()) {
            throw new ValidationException("Email không đúng định dạng.");
        }
        return email;
    }

    static void check(boolean condition, String message) {
        if (!condition) {
            throw new ValidationException(message);
        }
    }

    private static String limit(String text, String field, int maxLength) {
        if (text.length() > maxLength) {
            throw new ValidationException(field + " không được dài quá " + maxLength + " ký tự.");
        }
        return text;
    }
}
