package vn.qlda.service;

import vn.qlda.model.User;

/** Phiên đăng nhập: người dùng và mã phiên dùng để xác thực với máy chủ thông báo. */
public record UserSession(User user, String token) {
}
