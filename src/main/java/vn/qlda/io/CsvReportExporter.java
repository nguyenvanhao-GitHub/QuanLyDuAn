package vn.qlda.io;

import java.io.IOException;
import java.io.Writer;

import vn.qlda.model.Project;
import vn.qlda.model.Task;
import vn.qlda.util.Formats;
import vn.qlda.model.report.ProjectReport;

/** Xuất danh sách công việc ra CSV để mở bằng Excel. */
public class CsvReportExporter extends ReportExporter {

    @Override
    public String extension() {
        return "csv";
    }

    @Override
    public String description() {
        return "Bảng tính CSV (*.csv)";
    }

    @Override
    protected void writeBody(ProjectReport report, Writer writer) throws IOException {
        writer.write(Csv.BOM);
        Project project = report.project();
        Csv.writeRow(writer, "Dự án", project.getCode(), project.getName());
        Csv.writeRow(writer, "Ngày lập báo cáo", Formats.date(report.date()));
        Csv.writeRow(writer, "Tiến độ thực tế", percent(report.actualProgress()));
        Csv.writeRow(writer, "Tiến độ kế hoạch", percent(report.plannedProgress()));
        Csv.writeRow(writer, "Đánh giá", report.health());
        Csv.writeRow(writer, "");
        Csv.writeRow(writer, "STT", "Công việc", "Người thực hiện", "Ưu tiên", "Trạng thái",
                "Bắt đầu", "Hạn", "Tiến độ", "Quá hạn");
        int index = 1;
        for (Task task : report.tasks()) {
            Csv.writeRow(writer, index++, task.getTitle(), task.getAssigneeName(), task.getPriority(),
                    task.getStatus(), Formats.date(task.getStartDate()), Formats.date(task.getDueDate()),
                    percent(task.getProgress()), task.isOverdue(report.date()) ? "Có" : "");
        }
    }
}
