package vn.qlda.view.component;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;
import java.io.Serial;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.Scrollable;
import javax.swing.ToolTipManager;

import vn.qlda.model.Project;
import vn.qlda.model.Task;
import vn.qlda.util.Formats;
import vn.qlda.view.Theme;

/**
 * Biểu đồ Gantt tự vẽ bằng Java2D: thanh công việc có phần đã hoàn thành, mũi tên phụ thuộc, vạch ngày hôm
 * nay và đường găng.
 */
public final class GanttChart extends JComponent implements Scrollable {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int LABEL_WIDTH = 270;
    private static final int HEADER_HEIGHT = 46;
    private static final int ROW_HEIGHT = 38;
    private static final int BAR_HEIGHT = 18;
    private static final int MIN_DAY_WIDTH = 9;
    private static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("dd/MM");

    private transient List<Task> tasks = List.of();
    private transient Map<Long, Set<Long>> dependencies = Map.of();
    private transient Set<Long> critical = Set.of();
    private LocalDate from = LocalDate.now();
    private LocalDate to = from.plusDays(30);
    private transient Consumer<Task> onOpen = task -> { };

    public GanttChart() {
        ToolTipManager.sharedInstance().registerComponent(this);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                Task task = taskAt(event.getY());
                if (event.getClickCount() == 2 && task != null) {
                    onOpen.accept(task);
                }
            }
        });
    }

    public void setData(Project project, List<Task> newTasks, Map<Long, Set<Long>> newDependencies,
                        Set<Long> criticalIds) {
        tasks = List.copyOf(newTasks);
        dependencies = newDependencies;
        critical = criticalIds;
        from = project.getStartDate();
        to = project.getEndDate();
        revalidate();
        repaint();
    }

    public void onOpen(Consumer<Task> action) {
        onOpen = action;
    }

    private long dayCount() {
        return ChronoUnit.DAYS.between(from, to) + 1;
    }

    private double dayWidth() {
        return Math.max(MIN_DAY_WIDTH, (getWidth() - LABEL_WIDTH - 1) / (double) dayCount());
    }

    private int xOf(LocalDate date) {
        return LABEL_WIDTH + (int) Math.round(ChronoUnit.DAYS.between(from, date) * dayWidth());
    }

    private Rectangle barOf(int row) {
        Task task = tasks.get(row);
        int x = xOf(task.getStartDate());
        int right = xOf(task.getDueDate().plusDays(1));
        return new Rectangle(x + 1, HEADER_HEIGHT + row * ROW_HEIGHT + (ROW_HEIGHT - BAR_HEIGHT) / 2,
                Math.max(4, right - x - 2), BAR_HEIGHT);
    }

    private Task taskAt(int y) {
        int row = (y - HEADER_HEIGHT) / ROW_HEIGHT;
        return y >= HEADER_HEIGHT && row < tasks.size() ? tasks.get(row) : null;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(LABEL_WIDTH + (int) dayCount() * MIN_DAY_WIDTH,
                HEADER_HEIGHT + Math.max(4, tasks.size()) * ROW_HEIGHT);
    }

    @Override
    public String getToolTipText(MouseEvent event) {
        Task task = taskAt(event.getY());
        if (task == null) {
            return null;
        }
        return task.getTitle() + " | " + Formats.date(task.getStartDate()) + " - " + Formats.date(task.getDueDate())
                + " | " + task.getProgress() + "%" + (critical.contains(task.getId()) ? " | thuộc đường găng" : "");
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = Painting.smooth(graphics);
        try {
            g.setColor(Theme.SURFACE);
            g.fillRect(0, 0, getWidth(), getHeight());
            paintCalendar(g);
            paintToday(g);
            paintDependencies(g);
            for (int row = 0; row < tasks.size(); row++) {
                paintRow(g, row);
            }
        } finally {
            g.dispose();
        }
    }

    private void paintCalendar(Graphics2D g) {
        int bottom = HEADER_HEIGHT + tasks.size() * ROW_HEIGHT;
        g.setFont(Theme.font(Font.PLAIN, 12f));
        FontMetrics metrics = g.getFontMetrics();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            int x = xOf(day);
            boolean weekend = day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY;
            if (weekend) {
                g.setColor(new Color(0xF5F7F6));
                g.fillRect(x, HEADER_HEIGHT, xOf(day.plusDays(1)) - x, bottom - HEADER_HEIGHT);
            }
            if (day.getDayOfWeek() == DayOfWeek.MONDAY) {
                g.setColor(Theme.TRACK);
                g.drawLine(x, HEADER_HEIGHT - 14, x, bottom);
                String label = DAY_MONTH.format(day);
                if (x + metrics.stringWidth(label) < getWidth()) {
                    g.setColor(Theme.MUTED);
                    g.drawString(label, x + 4, HEADER_HEIGHT - 12);
                }
            }
        }
        g.setColor(Theme.MUTED);
        g.setFont(Theme.font(Font.BOLD, 13f));
        g.drawString("Công việc", 12, HEADER_HEIGHT - 12);
        g.setColor(Theme.BORDER);
        g.drawLine(0, HEADER_HEIGHT, getWidth(), HEADER_HEIGHT);
    }

    private void paintRow(Graphics2D g, int row) {
        Task task = tasks.get(row);
        int y = HEADER_HEIGHT + row * ROW_HEIGHT;
        g.setColor(Theme.TRACK);
        g.drawLine(0, y + ROW_HEIGHT, getWidth(), y + ROW_HEIGHT);

        g.setColor(Theme.TEXT);
        g.setFont(Theme.font(Font.PLAIN, 13f));
        g.drawString(Painting.fit(g.getFontMetrics(), task.getTitle(), LABEL_WIDTH - 24), 12, y + 17);
        g.setColor(Theme.MUTED);
        g.setFont(Theme.font(Font.PLAIN, 11.5f));
        String assignee = task.getAssigneeName() == null ? "chưa phân công" : task.getAssigneeName();
        g.drawString(Painting.fit(g.getFontMetrics(), assignee, LABEL_WIDTH - 24), 12, y + 32);

        Rectangle bar = barOf(row);
        Color color = critical.contains(task.getId()) ? Theme.DANGER : Theme.PRIMARY;
        g.setColor(Theme.tint(color, 0.28));
        g.fillRoundRect(bar.x, bar.y, bar.width, bar.height, 7, 7);
        int done = (int) Math.round(bar.width * task.getProgress() / 100.0);
        if (done > 0) {
            g.setColor(color);
            g.fillRoundRect(bar.x, bar.y, done, bar.height, 7, 7);
        }
        paintPercent(g, task, bar);
    }

    private void paintPercent(Graphics2D g, Task task, Rectangle bar) {
        String percent = task.getProgress() + "%";
        g.setFont(Theme.font(Font.BOLD, 11f));
        int width = g.getFontMetrics().stringWidth(percent);
        int x = bar.x + bar.width + 5;
        if (x + width < getWidth() - 2) {
            g.setColor(Theme.SURFACE);
            g.fillRect(x - 2, bar.y + 2, width + 4, BAR_HEIGHT - 4);
            g.setColor(Theme.MUTED);
            g.drawString(percent, x, bar.y + 13);
        }
    }

    private void paintDependencies(Graphics2D g) {
        Map<Long, Integer> rowById = new HashMap<>();
        for (int row = 0; row < tasks.size(); row++) {
            rowById.put(tasks.get(row).getId(), row);
        }
        g.setStroke(new BasicStroke(1.3f));
        dependencies.forEach((taskId, before) -> before.forEach(id -> {
            Integer target = rowById.get(taskId);
            Integer source = rowById.get(id);
            if (target != null && source != null) {
                paintArrow(g, barOf(source), barOf(target));
            }
        }));
    }

    /** Đường gấp khúc từ cuối thanh trước, đi dọc, rồi rẽ vào đầu thanh sau. */
    private static void paintArrow(Graphics2D g, Rectangle source, Rectangle target) {
        double startX = source.getMaxX() - 5;
        double startY = target.y > source.y ? source.getMaxY() : source.y;
        double endX = target.x - 1;
        double endY = target.getCenterY();
        if (endX < startX) {
            startX = endX - 8;
        }
        g.setColor(Theme.NEUTRAL);
        Path2D line = new Path2D.Double();
        line.moveTo(startX, startY);
        line.lineTo(startX, endY);
        line.lineTo(endX - 5, endY);
        g.draw(line);
        Path2D head = new Path2D.Double();
        head.moveTo(endX, endY);
        head.lineTo(endX - 6, endY - 4);
        head.lineTo(endX - 6, endY + 4);
        head.closePath();
        g.fill(head);
    }

    private void paintToday(Graphics2D g) {
        LocalDate today = LocalDate.now();
        if (today.isBefore(from) || today.isAfter(to)) {
            return;
        }
        int x = xOf(today) + (int) (dayWidth() / 2);
        g.setColor(Theme.INFO);
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[]{5, 4}, 0));
        g.drawLine(x, HEADER_HEIGHT - 8, x, HEADER_HEIGHT + tasks.size() * ROW_HEIGHT);
        g.setFont(Theme.font(Font.BOLD, 12f));
        String label = "Hôm nay";
        g.drawString(label, x - g.getFontMetrics().stringWidth(label) / 2, 15);
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return new Dimension(800, 400);
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
        return ROW_HEIGHT / 2;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
        return ROW_HEIGHT * 5;
    }

    /** Giãn theo khung nhìn khi đủ chỗ, chỉ cuộn khi dự án dài. */
    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getParent() instanceof JViewport viewport && viewport.getWidth() > getPreferredSize().width;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return getParent() instanceof JViewport viewport && viewport.getHeight() > getPreferredSize().height;
    }
}
