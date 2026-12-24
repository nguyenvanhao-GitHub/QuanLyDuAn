package vn.qlda.view.component;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.Timer;

import vn.qlda.view.Theme;

/** Thông báo nhỏ hiện ở góc dưới bên phải cửa sổ rồi tự biến mất. Bấm vào để đóng ngay. */
public final class Toast extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int WIDTH = 340;
    private static final int TEXT_WIDTH = 228; // Swing phóng đơn vị px của HTML lên 1,3 lần
    private static final int GAP = 10;
    private static final int VISIBLE_MS = 5_000;
    private static final int MAX_VISIBLE = 4;

    private final Color accent;

    private Toast(String message, Color accent) {
        super(new BorderLayout());
        this.accent = accent;
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(12, 20, 12, 14));
        JLabel label = new JLabel("<html><body style='width:" + TEXT_WIDTH + "px'>"
                + message.replace("&", "&amp;").replace("<", "&lt;") + "</body></html>");
        add(label);
    }

    public static void info(JFrame frame, String message) {
        show(frame, message, Theme.PRIMARY);
    }

    public static void error(JFrame frame, String message) {
        show(frame, message, Theme.DANGER);
    }

    private static void show(JFrame frame, String message, Color accent) {
        Toast toast = new Toast(message, accent);
        JLayeredPane pane = frame.getLayeredPane();
        List<Toast> current = visible(pane);
        if (current.size() >= MAX_VISIBLE) {
            pane.remove(current.get(current.size() - 1));
        }
        pane.add(toast, JLayeredPane.POPUP_LAYER, 0);
        arrange(pane);
        Timer timer = new Timer(VISIBLE_MS, event -> dismiss(toast, pane));
        timer.setRepeats(false);
        timer.start();
        toast.addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                dismiss(toast, pane);
            }
        });
    }

    /** Các thông báo đang hiện, mới nhất đứng đầu. */
    private static List<Toast> visible(JLayeredPane pane) {
        List<Toast> toasts = new ArrayList<>();
        for (Component component : pane.getComponentsInLayer(JLayeredPane.POPUP_LAYER)) {
            if (component instanceof Toast toast) {
                toasts.add(toast);
            }
        }
        return toasts;
    }

    private static void dismiss(Toast toast, JLayeredPane pane) {
        pane.remove(toast);
        arrange(pane);
    }

    private static void arrange(JLayeredPane pane) {
        int y = pane.getHeight() - GAP * 2;
        for (Toast toast : visible(pane)) {
            Dimension size = new Dimension(WIDTH, toast.getPreferredSize().height);
            y -= size.height;
            toast.setSize(size);
            toast.setLocation(new Point(pane.getWidth() - WIDTH - GAP * 2, y));
            toast.validate();
            y -= GAP;
        }
        pane.repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Painting.smooth(graphics);
        try {
            g.setColor(Theme.SURFACE);
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.setColor(Theme.BORDER.darker());
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 12, 12);
            g.setColor(accent);
            g.fillOval(8, getHeight() / 2 - 4, 8, 8);
        } finally {
            g.dispose();
        }
    }
}
