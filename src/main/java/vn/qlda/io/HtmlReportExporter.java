package vn.qlda.io;

import java.io.IOException;
import java.io.Writer;

import vn.qlda.model.Project;
import vn.qlda.model.Task;
import vn.qlda.util.Formats;
import vn.qlda.model.report.ProjectReport;
import vn.qlda.model.report.ProjectReport.MemberStats;

/** Xuất báo cáo dạng trang HTML, mở bằng trình duyệt để xem hoặc in ra PDF. */
public class HtmlReportExporter extends ReportExporter {

    private static final String STYLE = """
            body{font-family:"Segoe UI",Arial,sans-serif;color:#1f2a37;max-width:960px;margin:32px auto;padding:0 16px}
            h1{font-size:24px;margin-bottom:4px} h2{font-size:17px;margin-top:28px}
            .meta{color:#5b6776} table{border-collapse:collapse;width:100%;font-size:14px}
            th,td{border-bottom:1px solid #d9dee5;padding:7px 8px;text-align:left} th{background:#f1f4f7}
            .late{color:#b42318;font-weight:600} .num{text-align:right}
            @media print{body{margin:0;max-width:none}}
            """;

    @Override
    public String extension() {
        return "html";
    }

    @Override
    public String description() {
        return "Trang web để xem và in (*.html)";
    }

    @Override
    protected void writeBody(ProjectReport report, Writer writer) throws IOException {
        Project project = report.project();
        writer.write("<!DOCTYPE html>\n<html lang=\"vi\"><head><meta charset=\"UTF-8\"><title>Báo cáo "
                + escape(project.getCode()) + "</title><style>" + STYLE + "</style></head><body>\n");
        writer.write("<h1>Báo cáo tiến độ: " + escape(project.getName()) + "</h1>\n<p class=\"meta\">Mã "
                + escape(project.getCode()) + " | Quản lý: " + escape(project.getManagerName()) + " | "
                + Formats.date(project.getStartDate()) + " - " + Formats.date(project.getEndDate())
                + " | Lập ngày " + Formats.date(report.date()) + "</p>\n");
        writer.write("<p>Thực tế <b>" + percent(report.actualProgress()) + "</b>, kế hoạch <b>"
                + percent(report.plannedProgress()) + "</b>, quá hạn <b>" + report.overdueCount()
                + "</b> công việc. Đánh giá: <b>" + escape(report.health().getLabel()) + "</b>.</p>\n");
        writeTasks(report, writer);
        writeMembers(report, writer);
        writer.write("</body></html>\n");
    }

    private static void writeTasks(ProjectReport report, Writer writer) throws IOException {
        writer.write("<h2>Công việc</h2>\n<table><tr><th>Công việc</th><th>Người thực hiện</th><th>Trạng thái</th>"
                + "<th>Bắt đầu</th><th>Hạn</th><th class=\"num\">Tiến độ</th></tr>\n");
        for (Task task : report.tasks()) {
            String late = task.isOverdue(report.date()) ? " class=\"late\"" : "";
            writer.write("<tr><td>" + escape(task.getTitle()) + "</td><td>" + escape(task.getAssigneeName())
                    + "</td><td>" + escape(task.getStatus().getLabel()) + "</td><td>"
                    + Formats.date(task.getStartDate()) + "</td><td" + late + ">"
                    + Formats.date(task.getDueDate()) + "</td><td class=\"num\">" + percent(task.getProgress())
                    + "</td></tr>\n");
        }
        writer.write("</table>\n");
    }

    private static void writeMembers(ProjectReport report, Writer writer) throws IOException {
        writer.write("<h2>Thành viên</h2>\n<table><tr><th>Họ tên</th><th class=\"num\">Số việc</th>"
                + "<th class=\"num\">Đã xong</th><th class=\"num\">Quá hạn</th>"
                + "<th class=\"num\">Tiến độ trung bình</th></tr>\n");
        for (MemberStats member : report.members()) {
            writer.write("<tr><td>" + escape(member.name()) + "</td><td class=\"num\">" + member.total()
                    + "</td><td class=\"num\">" + member.done() + "</td><td class=\"num\">" + member.overdue()
                    + "</td><td class=\"num\">" + percent(member.averageProgress()) + "</td></tr>\n");
        }
        writer.write("</table>\n");
    }

    /** Dữ liệu người dùng nhập phải được vô hiệu hóa trước khi đưa vào HTML (chống chèn mã). */
    private static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
