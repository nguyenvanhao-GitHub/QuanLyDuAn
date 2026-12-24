package vn.qlda.model;

/** Vai trò của người dùng, quyết định các chức năng được phép sử dụng. */
public enum Role {
    ADMIN("Quản trị viên"),
    MANAGER("Quản lý dự án"),
    MEMBER("Thành viên");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
