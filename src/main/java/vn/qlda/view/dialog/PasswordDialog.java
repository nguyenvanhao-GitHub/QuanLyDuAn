package vn.qlda.view.dialog;

import java.awt.Window;
import java.io.Serial;
import java.util.Arrays;

import javax.swing.JPasswordField;

import vn.qlda.controller.UserController;
import vn.qlda.exception.ValidationException;

/** Hộp thoại đổi mật khẩu của chính mình. */
public final class PasswordDialog extends FormDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient UserController controller;
    private final transient Runnable onSuccess;
    private final JPasswordField current = new JPasswordField(24);
    private final JPasswordField fresh = new JPasswordField();
    private final JPasswordField again = new JPasswordField();

    public PasswordDialog(Window owner, UserController controller, Runnable onSuccess) {
        super(owner, "Đổi mật khẩu", "Đổi mật khẩu");
        this.controller = controller;
        this.onSuccess = onSuccess;
        addRow("Mật khẩu hiện tại", current);
        addRow("Mật khẩu mới", fresh);
        addRow("Nhập lại mật khẩu mới", again);
    }

    @Override
    protected void submit() {
        if (!Arrays.equals(fresh.getPassword(), again.getPassword())) {
            throw new ValidationException("Hai lần nhập mật khẩu mới không giống nhau.");
        }
        controller.changePassword(current.getPassword(), fresh.getPassword(), () -> {
            dispose();
            onSuccess.run();
        }, this::fail);
    }
}
