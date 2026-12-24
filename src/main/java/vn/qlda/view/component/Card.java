package vn.qlda.view.component;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.io.Serial;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;

import vn.qlda.view.Theme;

/** Khung trắng bo góc, có thể kèm tiêu đề. */
public class Card extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int ARC = 14;

    public Card() {
        super(new BorderLayout(0, 12));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
    }

    public Card(String title) {
        this();
        JLabel label = new JLabel(title);
        label.setFont(Theme.font(Font.BOLD, 15f));
        add(label, BorderLayout.NORTH);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Painting.smooth(graphics);
        try {
            g.setColor(Theme.SURFACE);
            g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
            g.setColor(Theme.BORDER);
            g.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
        } finally {
            g.dispose();
        }
        super.paintComponent(graphics);
    }
}
