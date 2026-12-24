package vn.qlda.controller;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

import vn.qlda.concurrent.BackgroundExecutor;
import vn.qlda.io.CsvReportExporter;
import vn.qlda.io.HtmlReportExporter;
import vn.qlda.io.ReportExporter;
import vn.qlda.model.User;
import vn.qlda.model.report.DashboardData;
import vn.qlda.model.report.ProjectReport;
import vn.qlda.service.ReportService;

/** Điều khiển màn hình tổng quan và báo cáo. */
public class ReportController extends BaseController {

    private final ReportService reportService;
    private final List<ReportExporter> exporters = List.of(new HtmlReportExporter(), new CsvReportExporter());

    public ReportController(BackgroundExecutor background, User actor, ReportService reportService) {
        super(background, actor);
        this.reportService = reportService;
    }

    public List<ReportExporter> exporters() {
        return exporters;
    }

    public void loadDashboard(Consumer<DashboardData> onSuccess, Consumer<String> onError) {
        run(() -> reportService.dashboard(actor), onSuccess, onError);
    }

    public void loadReport(long projectId, Consumer<ProjectReport> onSuccess, Consumer<String> onError) {
        run(() -> reportService.projectReport(actor, projectId), onSuccess, onError);
    }

    public void export(ProjectReport report, ReportExporter exporter, Path file, Consumer<Path> onSuccess,
                       Consumer<String> onError) {
        run(() -> {
            exporter.export(report, file);
            return file;
        }, onSuccess, onError);
    }
}
