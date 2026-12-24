package vn.qlda.view.panel;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;
import java.io.Serial;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import vn.qlda.controller.ReportController;
import vn.qlda.model.ProgressLog;
import vn.qlda.model.Task;
import vn.qlda.model.report.DashboardData;
import vn.qlda.view.AppWindow;
import vn.qlda.view.Theme;
import vn.qlda.view.component.Card;
import vn.qlda.view.component.DataTable;
import vn.qlda.view.component.DonutChart;
import vn.qlda.view.component.DueDate;
import vn.qlda.view.component.ObjectTableModel.Column;
import vn.qlda.view.component.ProgressComparison;
import vn.qlda.view.component.StatCard;

/** Màn hình tổng quan. */
public final class DashboardPanel extends BasePanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm dd/MM");

    private final transient ReportController controller;
    private final StatCard projects = new StatCard("Dự án đang thực hiện");
    private final StatCard open = new StatCard("Công việc chưa xong");
    private final StatCard review = new StatCard("Chờ duyệt");
    private final StatCard overdue = new StatCard("Quá hạn");
    private final DonutChart donut = new DonutChart();
    private final ProgressComparison comparison = new ProgressComparison();
    private final DataTable<Task> dueSoon = new DataTable<>(List.of(
            new Column<>("Công việc", String.class, 190, Task::getTitle),
            new Column<>("Dự án", String.class, 70, Task::getProjectCode),
            new Column<>("Hạn", DueDate.class, 90,
                    task -> new DueDate(task.getDueDate(), task.isOverdue(LocalDate.now())))));
    private final DataTable<ProgressLog> logs = new DataTable<>(List.of(
            new Column<>("Lúc", String.class, 112, log -> TIME.format(log.getCreatedAt())),
            new Column<>("Người làm", String.class, 124, ProgressLog::getUserName),
            new Column<>("Công việc", String.class, 130, ProgressLog::getTaskTitle),
            new Column<>("Tiến độ", String.class, 66, log -> log.getProgress() + "%")));

    public DashboardPanel(AppWindow window, ReportController controller) {
        super(window);
        this.controller = controller;
        dueSoon.setEmptyText("Không có công việc nào đến hạn trong 7 ngày tới");

        JPanel stats = row(new GridLayout(1, 4, 14, 0), projects, open, review, overdue);
        JPanel body = row(new GridLayout(2, 2, 14, 14),
                card("Công việc theo trạng thái", donut),
                card("Tiến độ dự án", scroll(comparison)),
                card("Sắp đến hạn và quá hạn", scroll(dueSoon)),
                card("Cập nhật gần đây", scroll(logs)));
        add(stats, BorderLayout.NORTH);
        add(body, BorderLayout.CENTER);
    }

    private static Card card(String title, Component content) {
        Card card = new Card(title);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private static JScrollPane scroll(Component content) {
        JScrollPane pane = new JScrollPane(content);
        pane.setBorder(BorderFactory.createEmptyBorder());
        pane.getViewport().setBackground(Theme.SURFACE);
        return pane;
    }

    @Override
    public String title() {
        return "Tổng quan";
    }

    @Override
    public void refresh() {
        controller.loadDashboard(this::show, window::showError);
    }

    private void show(DashboardData data) {
        projects.setValue(data.activeProjects(), Theme.TEXT);
        open.setValue(data.openTasks(), Theme.TEXT);
        review.setValue(data.reviewTasks(), data.reviewTasks() > 0 ? Theme.WARNING : Theme.TEXT);
        overdue.setValue(data.overdueTasks(), data.overdueTasks() > 0 ? Theme.DANGER : Theme.TEXT);
        donut.setData(data.countByStatus());
        comparison.setData(data.projects());
        dueSoon.setRows(data.dueSoon());
        logs.setRows(data.recentLogs());
    }
}
