package vn.qlda.io;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PushbackReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import vn.qlda.exception.AppException;
import vn.qlda.model.Priority;
import vn.qlda.model.Task;
import vn.qlda.util.Formats;

/**
 * Đọc danh sách công việc từ tệp CSV. Tệp được đọc tuần tự từng dòng; dòng sai được ghi lại kèm số dòng
 * thay vì dừng ở lỗi đầu tiên, để người dùng sửa một lần cho xong.
 */
public final class TaskCsvReader {

    private static final String[] HEADER =
            {"Tên công việc", "Mô tả", "Tên đăng nhập người thực hiện", "Ưu tiên", "Ngày bắt đầu", "Hạn hoàn thành"};

    /** Kết quả đọc tệp. */
    public record Result(List<Task> tasks, List<String> errors) {
    }

    private final Map<String, Long> userIdByUsername;

    /** @param userIdByUsername các thành viên của dự án, khóa là tên đăng nhập */
    public TaskCsvReader(Map<String, Long> userIdByUsername) {
        this.userIdByUsername = userIdByUsername;
    }

    public Result read(Path file) {
        List<Task> tasks = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        try (BufferedReader buffered = Files.newBufferedReader(file, StandardCharsets.UTF_8);
             PushbackReader reader = Csv.open(buffered)) {
            Csv.readRow(reader); // bỏ qua dòng tiêu đề
            int row = 1;
            List<String> cells;
            while ((cells = Csv.readRow(reader)) != null) {
                row++;
                if (cells.stream().allMatch(String::isEmpty)) {
                    continue;
                }
                try {
                    tasks.add(parse(cells));
                } catch (IllegalArgumentException e) {
                    errors.add("Dòng " + row + ": " + e.getMessage());
                }
            }
        } catch (IOException e) {
            throw new AppException("Không đọc được tệp CSV. Hãy kiểm tra tệp được lưu dạng UTF-8.", e);
        }
        return new Result(tasks, errors);
    }

    private Task parse(List<String> cells) {
        if (cells.size() < HEADER.length) {
            throw new IllegalArgumentException("cần " + HEADER.length + " cột nhưng chỉ có " + cells.size());
        }
        Task task = new Task();
        if (cells.get(0).isEmpty()) {
            throw new IllegalArgumentException("thiếu tên công việc");
        }
        task.setTitle(cells.get(0));
        task.setDescription(cells.get(1));
        task.setAssigneeId(parseUser(cells.get(2)));
        task.setPriority(parsePriority(cells.get(3)));
        task.setStartDate(parseDate(cells.get(4)));
        task.setDueDate(parseDate(cells.get(5)));
        return task;
    }

    private Long parseUser(String username) {
        if (username.isEmpty()) {
            return null;
        }
        Long id = userIdByUsername.get(username.toLowerCase());
        if (id == null) {
            throw new IllegalArgumentException("\"" + username + "\" không phải thành viên của dự án");
        }
        return id;
    }

    private static Priority parsePriority(String label) {
        if (label.isEmpty()) {
            return Priority.MEDIUM;
        }
        for (Priority priority : Priority.values()) {
            if (priority.getLabel().equalsIgnoreCase(label)) {
                return priority;
            }
        }
        throw new IllegalArgumentException("mức ưu tiên \"" + label + "\" không hợp lệ");
    }

    private static LocalDate parseDate(String text) {
        try {
            return LocalDate.parse(text, Formats.DATE);
        } catch (DateTimeException e) {
            throw new IllegalArgumentException("ngày \"" + text + "\" phải có dạng dd/MM/yyyy", e);
        }
    }

    /** Ghi tệp mẫu để người dùng điền. */
    public static void writeTemplate(Path file, String sampleUsername, LocalDate start) {
        try {
            SafeFiles.write(file, temp -> {
                try (Writer writer = Files.newBufferedWriter(temp, StandardCharsets.UTF_8)) {
                    writer.write(Csv.BOM);
                    Csv.writeRow(writer, (Object[]) HEADER);
                    Csv.writeRow(writer, "Khảo sát yêu cầu", "Phỏng vấn người dùng, ghi lại yêu cầu",
                            sampleUsername, Priority.HIGH, Formats.date(start), Formats.date(start.plusDays(2)));
                }
            });
        } catch (IOException e) {
            throw new AppException("Không ghi được tệp mẫu: " + e.getMessage(), e);
        }
    }
}
