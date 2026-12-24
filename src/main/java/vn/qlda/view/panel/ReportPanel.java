package vn.qlda.view.panel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.io.Serial;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;

import vn.qlda.controller.ProjectController;
import vn.qlda.controller.ReportController;
import vn.qlda.io.ReportExporter;
import vn.qlda.model.Project;
import vn.qlda.model.report.ProjectReport;
import vn.qlda.model.report.ProjectReport.MemberStats;
import vn.qlda.view.AppWindow;
import vn.qlda.view.Theme;
import vn.qlda.view.component.Card;
import vn.qlda.view.component.DataTable;
import vn.qlda.view.component.DonutChart;
import vn.qlda.view.component.ObjectTableModel.Column;
import vn.qlda.view.component.Percent;
import vn.qlda.view.component.ProjectCombo;
import vn.qlda.view.component.StatCard;

/** Màn hình báo cáo tiến độ của một dự án và xuất ra tệp. */
public final class ReportPanel extends BasePanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final int STATUS_WIDTH = 400;

    private final transient ReportController reports;
    private final transient ProjectController projects;
    private final ProjectCombo project = new ProjectCombo(null, this::reload);
    private final StatCard actual = new StatCard("Tiến độ thực tế");
    private final StatCard planned = new StatCard("Tiến độ theo kế hoạch");
    private final StatCard overdue = new StatCard("Công việc quá hạn");
    private final StatCard health = new StatCard("Đánh giá");
    private final DonutChart donut = new DonutChart();
    private final DataTable<MemberStats> members = new DataTable<>(List.of(
            new Column<>("Thành viên", String.class, 160, MemberStats::name),
            new Column<>("Số việc", Number.class, 75, MemberStats::total),
            new Column<>("Đã xong", Number.class, 80, MemberStats::done),
            new Column<>("Quá hạn", Number.class, 80, MemberStats::overdue),
            new Column<>("Trung bình", Percent.class, 130,
                    member -> new Percent((int) Math.round(member.averageProgress())))));
    private transient ProjectReport current;

    public ReportPanel(AppWindow window, ReportController reports, ProjectController projects) {
        super(window);
        this.reports = reports;
        this.projects = projects;
        JPanel exports = rightRow(reports.exporters().stream()
                .map(exporter -> button("Xuất " + exporter.extension().toUpperCase(), () -> export(exporter)))
                .toArray(JComponent[]::new));
        JPanel top = row(new BorderLayout(0, 14));
        top.add(toolbar(leftRow(project), exports), BorderLayout.NORTH);
        top.add(row(new GridLayout(1, 4, 14, 0), actual, planned, overdue, health), BorderLayout.CENTER);

        Card statusCard = new Card("Công việc theo trạng thái");
        statusCard.add(donut, BorderLayout.CENTER);
        Card memberCard = new Card("Khối lượng theo thành viên");
        JScrollPane scroll = new JScrollPane(members);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        memberCard.add(scroll, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);
        JPanel details = row(new BorderLayout(14, 0));
        statusCard.setPreferredSize(new Dimension(STATUS_WIDTH, 0));
        details.add(statusCard, BorderLayout.WEST);
        details.add(memberCard, BorderLayout.CENTER);
        add(details, BorderLayout.CENTER);
    }

    @Override
    public String title() {
        return "Báo cáo";
    }

    @Override
    public void refresh() {
        projects.loadProjects(loaded -> {
            project.setProjects(loaded);
            reload();
        }, window::showError);
    }

    private void reload() {
        Project chosen = project.selectedProject();
        if (chosen != null) {
            reports.loadReport(chosen.getId(), this::show, window::showError);
        }
    }

    private void show(ProjectReport report) {
        current = report;
        Color color = Theme.of(report.health());
        actual.setValue(Math.round(report.actualProgress()) + "%", color);
        planned.setValue(Math.round(report.plannedProgress()) + "%", Theme.TEXT);
        overdue.setValue(report.overdueCount(), report.overdueCount() > 0 ? Theme.DANGER : Theme.TEXT);
        health.setValue(report.health().getLabel(), color);
        donut.setData(report.countByStatus());
        members.setRows(report.members());
    }

    private void export(ReportExporter exporter) {
        if (current == null) {
            window.showError("Chưa có báo cáo để xuất.");
            return;
        }
        String name = "bao-cao-" + current.project().getCode().toLowerCase();
        window.chooseSaveFile(name, exporter.extension(), exporter.description()).ifPresent(path ->
                reports.export(current, exporter, path,
                        saved -> window.showInfo("Đã xuất báo cáo ra " + saved.getFileName()), window::showError));
    }
}
