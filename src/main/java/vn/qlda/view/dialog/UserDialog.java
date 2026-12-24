package vn.qlda.view.dialog;

import java.awt.Window;
import java.io.Serial;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

import vn.qlda.controller.UserController;
import vn.qlda.model.Role;
import vn.qlda.model.User;

/** Hộp thoại tạo và sửa tài khoản. */
public final class UserDialog extends FormDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient UserController controller;
    private final transient User user;
    private final JTextField username = new JTextField(28);
    private final JTextField fullName = new JTextField();
    private final JTextField email = new JTextField();
    private final JComboBox<Role> role = new JComboBox<>(Role.values());
    private final JPasswordField password = new JPasswordField();
    private final JCheckBox active = new JCheckBox("Được phép đăng nhập");

    public UserDialog(Window owner, UserController controller, User user) {
        super(owner, user.isNew() ? "Thêm người dùng" : "Sửa người dùng", "Lưu");
        this.controller = controller;
        this.user = user;
        addRow("Tên đăng nhập", username);
        addRow("Họ tên", fullName);
        addRow("Email", email);
        addRow("Vai trò", role);
        addRow("Mật khẩu", password);
        addHint(user.isNew() ? "Ít nhất 6 ký tự" : "Bỏ trống nếu không đổi mật khẩu");
        addRow("", active);

        username.setText(user.getUsername());
        username.setEditable(user.isNew());
        fullName.setText(user.getFullName());
        email.setText(user.getEmail());
        role.setSelectedItem(user.getRole());
        active.setSelected(user.isActive());
    }

    @Override
    protected void submit() {
        user.setUsername(username.getText());
        user.setFullName(fullName.getText());
        user.setEmail(email.getText());
        user.setRole((Role) role.getSelectedItem());
        user.setActive(active.isSelected());
        controller.save(user, password.getPassword(), this::dispose, this::fail);
    }
}
