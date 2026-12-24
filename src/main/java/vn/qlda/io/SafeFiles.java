package vn.qlda.io;

import java.io.IOException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Ghi tệp an toàn: nội dung được ghi ra tệp tạm trong cùng thư mục, xong xuôi mới đổi tên sang tệp đích.
 * Nếu lỗi giữa chừng (hết đĩa, mất điện) thì tệp cũ vẫn còn nguyên.
 */
final class SafeFiles {

    private SafeFiles() {
    }

    @FunctionalInterface
    interface FileBody {
        void writeTo(Path file) throws IOException;
    }

    static void write(Path target, FileBody body) throws IOException {
        Path absolute = target.toAbsolutePath();
        Files.createDirectories(absolute.getParent());
        Path temp = Files.createTempFile(absolute.getParent(), ".qlda", ".tmp");
        try {
            body.writeTo(temp);
            moveInto(temp, absolute);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void moveInto(Path temp, Path target) throws IOException {
        try {
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
