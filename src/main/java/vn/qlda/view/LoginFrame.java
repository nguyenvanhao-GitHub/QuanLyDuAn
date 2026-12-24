package vn.qlda.view;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.Serial;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

import com.formdev.flatlaf.FlatClientProperties;

import vn.qlda.controller.LoginController;
import vn.qlda.service.UserSession;
import vn.qlda.view.component.Painting;

/** Cửa sổ đăng nhập. */
public final class LoginFrame extends JFrame {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int FORM_WIDTH = 290;

    private final transient LoginController controller;
    private final transient Consumer<UserSession> onSuccess;
    private final JTextField username = new JTextField();
    private final JPasswordField password = new JPasswordField();
    private final JButton login = new JButton("Đăng nhập");
    private final JLabel message = new JLabel(" ");

    public LoginFrame(LoginController controller, Consumer<UserSession> onSuccess) {
        super("Quản lý dự án");
        this.controller = controller;
        this.onSuccess = onSuccess;
        password.putClientProperty(FlatClientProperties.STYLE, "showRevealButton:true");
        login.addActionListener(event -> submit());
        add(new BrandPanel(), BorderLayout.WEST);
        add(buildForm(), BorderLayout.CENTER);
        getRootPane().setDefaultButton(login);
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(800, 480);
        setResizable(false);
        setLocationRelativeTo(null);
    }

    private JPanel buildForm() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.SURFACE);
        form.setBorder(BorderFactory.createEmptyBorder(0, 40, 0, 40));
        JLabel title = new JLabel("Đăng nhập");
        title.setFont(Theme.font(Font.BOLD, 24f));
        message.setForeground(Theme.DANGER);
        JLabel userLabel = new JLabel("Tên đăng nhập");
        userLabel.setLabelFor(username);
        JLabel passwordLabel = new JLabel("Mật khẩu");
        passwordLabel.setLabelFor(password);
        JComponent[] rows = {title, userLabel, username, passwordLabel, password, message, login};
        int[] gapsBefore = {0, 22, 5, 14, 5, 8, 6};
        for (int i = 0; i < rows.length; i++) {
            GridBagConstraints c = new GridBagConstraints();
            c.gridy = i;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            c.insets = new Insets(gapsBefore[i], 0, 0, 0);
            form.add(rows[i], c);
        }
        return form;
    }

    private void submit() {
        login.setEnabled(false);
        message.setText(" ");
        controller.login(username.getText(), password.getPassword(), session -> {
            dispose();
            onSuccess.accept(session);
        }, error -> {
            message.setText("<html><body style='width:" + (FORM_WIDTH - 40) + "px'>" + error + "</body></html>");
            login.setEnabled(true);
            password.setText("");
            password.requestFocusInWindow();
        });
    }

    /** Nửa bên trái: tên ứng dụng và họa tiết các thanh kế hoạch. */
    private static final class BrandPanel extends JPanel {
        @Serial
        private static final long serialVersionUID = 1L;
        private static final int[][] BARS = {{40, 120}, {96, 150}, {96, 90}, {190, 130}, {250, 90}};

        BrandPanel() {
            setPreferredSize(new Dimension(380, 0));
            setBackground(Theme.SIDEBAR);
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = Painting.smooth(graphics);
            try {
                g.setColor(Color.WHITE);
                g.setFont(Theme.font(Font.BOLD, 28f));
                g.drawString("Quản lý dự án", 40, 92);
                g.setColor(Theme.SIDEBAR_TEXT);
                g.setFont(Theme.font(Font.PLAIN, 15f));
                g.drawString("Lập kế hoạch, phân công,", 40, 124);
                g.drawString("theo dõi tiến độ và báo cáo", 40, 146);
                int y = 230;
                for (int[] bar : BARS) {
                    g.setColor(Theme.SIDEBAR_ACTIVE);
                    g.fillRoundRect(bar[0], y, bar[1], 16, 8, 8);
                    g.setColor(new Color(0x3FA79C));
                    g.fillRoundRect(bar[0], y, Math.max(0, Math.min(bar[1], 215 - bar[0])), 16, 8, 8);
                    y += 32;
                }
                g.setColor(new Color(0xF0C36B));
                g.fillRect(215, 214, 2, 172);
            } finally {
                g.dispose();
            }
        }
    }
}
