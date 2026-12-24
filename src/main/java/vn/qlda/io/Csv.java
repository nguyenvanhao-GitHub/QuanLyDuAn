package vn.qlda.io;

import java.io.IOException;
import java.io.PushbackReader;
import java.io.Reader;
import java.io.Writer;
import java.util.ArrayList;
import java.util.List;

/** Đọc và ghi CSV theo RFC 4180: ô chứa dấu phẩy, ngoặc kép hoặc xuống dòng được đặt trong ngoặc kép. */
final class Csv {

    /** Dấu BOM giúp Excel nhận ra tệp là UTF-8 và hiển thị đúng tiếng Việt. */
    static final char BOM = '\uFEFF';

    private Csv() {
    }

    static void writeRow(Writer writer, Object... cells) throws IOException {
        for (int i = 0; i < cells.length; i++) {
            if (i > 0) {
                writer.write(',');
            }
            writer.write(escape(cells[i] == null ? "" : cells[i].toString()));
        }
        writer.write("\r\n");
    }

    private static String escape(String text) {
        String value = text;
        // Ô bắt đầu bằng các ký tự này bị Excel hiểu là công thức; thêm dấu nháy để vô hiệu hóa
        if (!value.isEmpty() && "=+-@".indexOf(value.charAt(0)) >= 0) {
            value = "'" + value;
        }
        boolean quoted = value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains("\r");
        return quoted ? "\"" + value.replace("\"", "\"\"") + "\"" : value;
    }

    /** Đọc một dòng dữ liệu; trả về {@code null} khi hết tệp. */
    static List<String> readRow(PushbackReader reader) throws IOException {
        int c = reader.read();
        if (c == -1) {
            return null;
        }
        reader.unread(c);
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        while (true) {
            c = reader.read();
            if (c == -1 || (!quoted && (c == '\n' || c == '\r'))) {
                if (c == '\r') {
                    skipLineFeed(reader);
                }
                cells.add(cell.toString().trim());
                return cells;
            }
            if (quoted) {
                quoted = readQuoted(reader, c, cell);
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                cells.add(cell.toString().trim());
                cell.setLength(0);
            } else {
                cell.append((char) c);
            }
        }
    }

    /** Xử lý một ký tự nằm trong ngoặc kép; trả về {@code false} khi gặp ngoặc đóng. */
    private static boolean readQuoted(PushbackReader reader, int c, StringBuilder cell) throws IOException {
        if (c != '"') {
            cell.append((char) c);
            return true;
        }
        int next = reader.read();
        if (next == '"') {
            cell.append('"');
            return true;
        }
        if (next != -1) {
            reader.unread(next);
        }
        return false;
    }

    private static void skipLineFeed(PushbackReader reader) throws IOException {
        int next = reader.read();
        if (next != '\n' && next != -1) {
            reader.unread(next);
        }
    }

    static PushbackReader open(Reader reader) throws IOException {
        PushbackReader pushback = new PushbackReader(reader, 2);
        int first = pushback.read();
        if (first != -1 && first != BOM) {
            pushback.unread(first);
        }
        return pushback;
    }
}
