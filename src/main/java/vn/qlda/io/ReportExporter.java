package vn.qlda.io;

import java.io.BufferedWriter;
import java.io.IOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import vn.qlda.exception.AppException;
import vn.qlda.model.report.ProjectReport;

/**
 * Khung xuất báo cáo (Template Method). Lớp cha lo việc mở, đóng, thay tệp an toàn và xử lý lỗi;
 * mỗi lớp con chỉ quyết định nội dung theo định dạng của mình.
 */
public abstract class ReportExporter {

    /** Phần mở rộng của tệp, không kèm dấu chấm. */
    public abstract String extension();

    public abstract String description();

    protected abstract void writeBody(ProjectReport report, Writer writer) throws IOException;

    public final void export(ProjectReport report, Path file) {
        try {
            SafeFiles.write(file, temp -> {
                try (BufferedWriter writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                    writeBody(report, writer);
                }
            });
        } catch (IOException e) {
            throw new AppException("Không ghi được báo cáo ra tệp: " + e.getMessage(), e);
        }
    }

    protected static String percent(double value) {
        return Math.round(value) + "%";
    }
}
