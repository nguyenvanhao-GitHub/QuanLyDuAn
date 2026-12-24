package vn.qlda.view.panel;

import java.awt.BorderLayout;
import java.awt.LayoutManager;
import java.io.Serial;

import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.formdev.flatlaf.FlatClientProperties;

import vn.qlda.event.AppEvent;
import vn.qlda.view.AppWindow;
import vn.qlda.view.Theme;

/** Lớp cha của mọi màn hình trong cửa sổ chính. */
public abstract class BasePanel extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int GAP = 8;

    protected final transient AppWindow window;

    protected BasePanel(AppWindow window) {
        super(new BorderLayout(0, 14));
        this.window = window;
        setBackground(Theme.BACKGROUND);
        setBorder(BorderFactory.createEmptyBorder(4, 24, 22, 24));
    }

    public abstract String title();

    /** Tải lại dữ liệu; được gọi khi mở màn hình và khi có sự kiện dữ liệu thay đổi. */
    public abstract void refresh();

    /** Nhận sự kiện của ứng dụng trên EDT. Mặc định bỏ qua. */
    public void handle(AppEvent event) {
        // các màn hình cần thì ghi đè
    }

    protected static JPanel row(LayoutManager layout, JComponent... components) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        for (JComponent component : components) {
            panel.add(component);
        }
        return panel;
    }

    /** Thanh công cụ: nhóm bộ lọc bên trái, nhóm nút bên phải. */
    protected static JPanel toolbar(JPanel left, JPanel right) {
        JPanel bar = new JPanel(new BorderLayout(12, 0));
        bar.setOpaque(false);
        bar.add(left, BorderLayout.CENTER);
        bar.add(right, BorderLayout.EAST);
        return bar;
    }

    protected static JPanel leftRow(JComponent... components) {
        JPanel panel = spacedRow(components);
        panel.add(Box.createHorizontalGlue());
        return panel;
    }

    protected static JPanel rightRow(JComponent... components) {
        return spacedRow(components);
    }

    /** Xếp ngang, cách đều nhau, canh giữa theo chiều dọc và không bị kéo giãn. */
    private static JPanel spacedRow(JComponent... components) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.X_AXIS));
        for (int i = 0; i < components.length; i++) {
            if (i > 0) {
                panel.add(Box.createHorizontalStrut(GAP));
            }
            components[i].setAlignmentY(CENTER_ALIGNMENT);
            boolean stretches = !(components[i] instanceof AbstractButton || components[i] instanceof JLabel);
            if (stretches) {
                components[i].setMaximumSize(components[i].getPreferredSize());
            }
            panel.add(components[i]);
        }
        return panel;
    }

    protected static JButton button(String text, Runnable action) {
        JButton button = new JButton(text);
        button.addActionListener(event -> action.run());
        return button;
    }

    /** Nút của thao tác chính trên màn hình. */
    protected static JButton primaryButton(String text, Runnable action) {
        JButton button = button(text, action);
        button.putClientProperty(FlatClientProperties.STYLE,
                "background:#0f766e; foreground:#ffffff; hoverBackground:#0c625b; pressedBackground:#0a524c;"
                        + "borderColor:#0f766e; hoverBorderColor:#0c625b; focusedBackground:#0f766e");
        return button;
    }

    protected static JLabel mutedLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(Theme.MUTED);
        return label;
    }
}
