package vn.qlda.view.component;

import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Arc2D;
import java.io.Serial;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.JComponent;

import vn.qlda.model.TaskStatus;
import vn.qlda.view.Theme;

/** Biểu đồ vành khuyên thể hiện cơ cấu công việc theo trạng thái, kèm chú giải có số lượng. */
public final class DonutChart extends JComponent {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int THICKNESS = 22;
    private static final int LEGEND_WIDTH = 170;
    private static final double GAP_DEGREES = 2;

    private transient Map<TaskStatus, Long> data = new EnumMap<>(TaskStatus.class);

    public DonutChart() {
        setPreferredSize(new Dimension(360, 190));
    }

    public void setData(Map<TaskStatus, Long> counts) {
        data = new EnumMap<>(counts);
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Painting.smooth(graphics);
        try {
            long total = data.values().stream().mapToLong(Long::longValue).sum();
            int size = Math.min(getHeight(), getWidth() - LEGEND_WIDTH) - 4;
            int y = (getHeight() - size) / 2;
            paintRing(g, 2, y, size, total);
            paintLegend(g, size + 28);
        } finally {
            g.dispose();
        }
    }

    private void paintRing(Graphics2D g, int x, int y, int size, long total) {
        double inset = THICKNESS / 2.0;
        double diameter = size - THICKNESS;
        g.setStroke(new BasicStroke(THICKNESS, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND));
        if (total == 0) {
            g.setColor(Theme.TRACK);
            g.draw(new Arc2D.Double(x + inset, y + inset, diameter, diameter, 0, 360, Arc2D.OPEN));
        }
        double start = 90;
        for (Map.Entry<TaskStatus, Long> entry : data.entrySet()) {
            if (entry.getValue() == 0) {
                continue;
            }
            double extent = 360.0 * entry.getValue() / total;
            double gap = extent < 360 ? GAP_DEGREES : 0;
            g.setColor(Theme.of(entry.getKey()));
            g.draw(new Arc2D.Double(x + inset, y + inset, diameter, diameter, start - gap / 2,
                    -(extent - gap), Arc2D.OPEN));
            start -= extent;
        }
        drawCentered(g, String.valueOf(total), Font.BOLD, 28f, x + size / 2, y + size / 2 + 4);
        g.setColor(Theme.MUTED);
        drawCentered(g, "công việc", Font.PLAIN, 13f, x + size / 2, y + size / 2 + 22);
    }

    private static void drawCentered(Graphics2D g, String text, int style, float size, int centerX, int baseline) {
        g.setFont(Theme.font(style, size));
        if (style == Font.BOLD) {
            g.setColor(Theme.TEXT);
        }
        g.drawString(text, centerX - g.getFontMetrics().stringWidth(text) / 2, baseline);
    }

    private void paintLegend(Graphics2D g, int x) {
        g.setFont(Theme.font(Font.PLAIN, 14f));
        FontMetrics metrics = g.getFontMetrics();
        int rowHeight = 28;
        int y = (getHeight() - rowHeight * data.size()) / 2 + metrics.getAscent();
        for (Map.Entry<TaskStatus, Long> entry : data.entrySet()) {
            g.setColor(Theme.of(entry.getKey()));
            g.fillRoundRect(x, y - 10, 11, 11, 4, 4);
            g.setColor(Theme.TEXT);
            g.drawString(entry.getKey().getLabel(), x + 20, y);
            String count = String.valueOf(entry.getValue());
            g.drawString(count, x + LEGEND_WIDTH - 40 - metrics.stringWidth(count), y);
            y += rowHeight;
        }
    }
}
