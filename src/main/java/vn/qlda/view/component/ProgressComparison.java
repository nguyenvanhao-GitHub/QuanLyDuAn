package vn.qlda.view.component;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.io.Serial;
import java.util.List;

import javax.swing.JComponent;

import vn.qlda.model.report.ProjectReport;
import vn.qlda.view.Theme;

/** So sánh tiến độ thực tế (thanh màu) với kế hoạch (vạch đứng) của từng dự án. */
public final class ProgressComparison extends JComponent {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int ROW_HEIGHT = 58;

    private transient List<ProjectReport> reports = List.of();

    public void setData(List<ProjectReport> data) {
        reports = List.copyOf(data);
        setPreferredSize(new Dimension(320, Math.max(1, reports.size()) * ROW_HEIGHT));
        revalidate();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Painting.smooth(graphics);
        try {
            if (reports.isEmpty()) {
                g.setColor(Theme.MUTED);
                g.setFont(Theme.font(Font.PLAIN, 14f));
                g.drawString("Chưa có dự án đang thực hiện", 0, 24);
            }
            int y = 0;
            for (ProjectReport report : reports) {
                paintRow(g, report, y);
                y += ROW_HEIGHT;
            }
        } finally {
            g.dispose();
        }
    }

    private void paintRow(Graphics2D g, ProjectReport report, int y) {
        int width = getWidth() - 2;
        g.setFont(Theme.font(Font.PLAIN, 14f));
        FontMetrics metrics = g.getFontMetrics();
        String numbers = Math.round(report.actualProgress()) + "% / kế hoạch "
                + Math.round(report.plannedProgress()) + "%";
        int numbersWidth = metrics.stringWidth(numbers);
        g.setColor(Theme.TEXT);
        g.drawString(Painting.fit(metrics, report.project().getName(), width - numbersWidth - 16), 0, y + 18);
        g.setColor(Theme.MUTED);
        g.drawString(numbers, width - numbersWidth, y + 18);
        Painting.bar(g, 0, y + 30, width, 8, report.actualProgress() / 100, Theme.of(report.health()));
        int plan = (int) Math.round((width - 2) * report.plannedProgress() / 100);
        g.setColor(Theme.TEXT);
        g.fillRect(plan, y + 26, 2, 16);
    }
}
