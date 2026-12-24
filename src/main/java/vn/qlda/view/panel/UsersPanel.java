package vn.qlda.view.panel;

import java.awt.BorderLayout;
import java.io.Serial;
import java.time.LocalDateTime;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JScrollPane;

import vn.qlda.controller.UserController;
import vn.qlda.model.Role;
import vn.qlda.model.User;
import vn.qlda.view.AppWindow;
import vn.qlda.view.component.DataTable;
import vn.qlda.view.component.ObjectTableModel.Column;
import vn.qlda.view.dialog.UserDialog;

/** Màn hình quản lý tài khoản, chỉ dành cho quản trị viên. */
public final class UsersPanel extends BasePanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient UserController controller;
    private final JButton edit = button("Sửa", this::editSelected);
    private final DataTable<User> table = new DataTable<>(List.of(
            new Column<>("Họ tên", String.class, 200, User::getFullName),
            new Column<>("Tên đăng nhập", String.class, 130, User::getUsername),
            new Column<>("Email", String.class, 200, User::getEmail),
            new Column<>("Vai trò", Role.class, 130, User::getRole),
            new Column<>("Tình trạng", String.class, 110, user -> user.isActive() ? "Đang hoạt động" : "Đã khóa"),
            new Column<>("Ngày tạo", LocalDateTime.class, 145, User::getCreatedAt)));

    public UsersPanel(AppWindow window, UserController controller) {
        super(window);
        this.controller = controller;
        JButton add = primaryButton("Thêm người dùng", () -> openDialog(new User()));
        add(toolbar(leftRow(mutedLabel("Khóa tài khoản thay cho xóa, để giữ lịch sử tiến độ.")),
                rightRow(edit, add)), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        table.onSelect(() -> edit.setEnabled(table.selected().isPresent()));
        table.onDoubleClick(this::openDialog);
        edit.setEnabled(false);
    }

    @Override
    public String title() {
        return "Người dùng";
    }

    @Override
    public void refresh() {
        controller.loadUsers(table::setRows, window::showError);
    }

    private void editSelected() {
        table.selected().ifPresent(this::openDialog);
    }

    private void openDialog(User user) {
        new UserDialog(window.frame(), controller, user).open();
        refresh();
    }
}
