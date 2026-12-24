package vn.qlda.io;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import vn.qlda.TestEnv;
import vn.qlda.exception.AccessDeniedException;
import vn.qlda.exception.BackupException;
import vn.qlda.model.Priority;
import vn.qlda.model.Project;
import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;
import vn.qlda.model.report.ProjectReport;
import vn.qlda.service.BackupService;

class FileIoTest {

    @TempDir
    Path temp;
    private TestEnv env;
    private BackupService backup;

    @BeforeEach
    void setUp() {
        env = new TestEnv(temp.resolve("backup"));
        backup = env.context.backupService();
    }

    @AfterEach
    void tearDown() {
        env.close();
    }

    @Test
    @DisplayName("Sao lưu, xóa dữ liệu rồi khôi phục: dữ liệu trở lại như cũ và vẫn thêm mới được")
    void restoresEverything() {
        Project project = env.project("DA1");
        Task first = env.task(project, "Việc một", 0, 1);
        env.task(project, "Việc hai", 2, 3, first);
        env.context.taskService().reportProgress(env.member, first.getId(), 30, "Ghi chú tiếng Việt");
        Path file = backup.backupNow(env.admin);

        env.context.projectService().delete(env.manager, project.getId());
        assertTrue(env.context.projectService().findAll(env.admin).isEmpty());

        backup.restore(env.admin, file);
        List<Task> restored = env.context.taskService().search(env.admin, TaskFilter.all());
        assertEquals(List.of("Việc một", "Việc hai"), restored.stream().map(Task::getTitle).toList());
        assertEquals(30, restored.get(0).getProgress());
        assertEquals("Ghi chú tiếng Việt",
                env.context.taskService().findHistory(env.admin, first.getId()).get(0).getNote());
        assertEquals(1, env.context.taskService().findDependencies(env.admin, project.getId()).size());
        env.task(project, "Việc ba", 4, 5); // khóa chính tự tăng không được đụng khóa cũ
    }

    @Test
    @DisplayName("Tệp bị sửa một byte hoặc không phải tệp sao lưu đều bị phát hiện")
    void detectsCorruption() throws IOException {
        Path file = backup.backupNow(env.admin);
        byte[] bytes = Files.readAllBytes(file);
        bytes[bytes.length / 2] ^= 1;
        Files.write(file, bytes);
        assertThrows(BackupException.class, () -> backup.restore(env.admin, file));

        Path fake = Files.writeString(temp.resolve("gia.bak"), "không phải tệp sao lưu");
        assertThrows(BackupException.class, () -> backup.restore(env.admin, fake));
        assertEquals(4, env.context.userService().findAll(env.admin).size());
    }

    @Test
    @DisplayName("Chỉ quản trị viên được sao lưu; bản tự động cũ được dọn bớt")
    void limitsAndPrunes() throws IOException {
        assertThrows(AccessDeniedException.class, () -> backup.backupNow(env.manager));
        for (int i = 0; i < 4; i++) {
            backup.backupAutomatically();
        }
        backup.backupNow(env.admin);
        assertEquals(2, backup.list().stream().filter(BackupService.Entry::automatic).count());
        assertEquals(3, backup.list().size());
        try (Stream<Path> files = Files.list(temp.resolve("backup"))) {
            assertFalse(files.anyMatch(f -> f.toString().endsWith(".tmp")), "còn sót tệp tạm");
        }
    }

    @Test
    @DisplayName("Xuất CSV và HTML: đúng UTF-8, vô hiệu hóa công thức Excel và mã HTML")
    void exportsSafely() throws IOException {
        Project project = env.project("DA1");
        env.task(project, "=HYPERLINK(\"x\"),<script>", 0, 1);
        ProjectReport report = env.context.reportService().projectReport(env.manager, project.getId());

        Path csv = temp.resolve("bao cao.csv");
        new CsvReportExporter().export(report, csv);
        String csvText = Files.readString(csv, StandardCharsets.UTF_8);
        assertEquals(Csv.BOM, csvText.charAt(0));
        assertTrue(csvText.contains("\"'=HYPERLINK(\"\"x\"\"),<script>\""));

        Path html = temp.resolve("bao cao.html");
        new HtmlReportExporter().export(report, html);
        String htmlText = Files.readString(html, StandardCharsets.UTF_8);
        assertFalse(htmlText.contains("<script>"));
        assertTrue(htmlText.contains("&lt;script&gt;") && htmlText.contains("Dự án thử nghiệm DA1"));
    }

    @Test
    @DisplayName("Nhập CSV: đọc dòng đúng, báo số dòng sai, tệp mẫu đọc lại được")
    void importsCsv() throws IOException {
        TaskCsvReader reader = new TaskCsvReader(Map.of("an", 7L));
        Path file = Files.writeString(temp.resolve("viec.csv"), """
                Tên,Mô tả,Người,Ưu tiên,Bắt đầu,Hạn
                "Họp, thống nhất","dòng ""một""\",an,Cao,01/02/2026,02/02/2026

                Ngày sai,,,,31/02/2026,01/03/2026
                Người lạ,,ai,,01/02/2026,02/02/2026
                Thiếu cột,an
                """);
        TaskCsvReader.Result result = reader.read(file);
        assertEquals(1, result.tasks().size());
        Task task = result.tasks().get(0);
        assertEquals("Họp, thống nhất", task.getTitle());
        assertEquals("dòng \"một\"", task.getDescription());
        assertEquals(Priority.HIGH, task.getPriority());
        assertEquals(7L, task.getAssigneeId());
        assertEquals(3, result.errors().size());
        assertTrue(result.errors().get(0).startsWith("Dòng 4"), result.errors().toString());

        Path template = temp.resolve("mau.csv");
        TaskCsvReader.writeTemplate(template, "an", env.today);
        assertEquals("Khảo sát yêu cầu", reader.read(template).tasks().get(0).getTitle());
    }
}
