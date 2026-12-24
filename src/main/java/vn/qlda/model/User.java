package vn.qlda.model;

import java.io.Serial;
import java.time.LocalDateTime;

/** Tài khoản người dùng. Mật khẩu chỉ được giữ dưới dạng chuỗi băm. */
public class User extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    private String username;
    private String passwordHash;
    private String fullName;
    private String email;
    private Role role = Role.MEMBER;
    private boolean active = true;
    private LocalDateTime createdAt;

    public User() {
    }

    public User(String username, String fullName, String email, Role role) {
        this.username = username;
        this.fullName = fullName;
        this.email = email;
        this.role = role;
    }

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public Role getRole() {
        return role;
    }

    public void setRole(Role role) {
        this.role = role;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    @Override
    public String toString() {
        return fullName;
    }
}
