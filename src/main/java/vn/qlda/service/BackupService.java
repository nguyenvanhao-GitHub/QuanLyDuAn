package vn.qlda.service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

import vn.qlda.dao.BackupDao;
import vn.qlda.db.Database;
import vn.qlda.exception.BackupException;
import vn.qlda.io.BackupFile;
import vn.qlda.model.BackupData;
import vn.qlda.model.User;

/**
 * Sao lưu và khôi phục dữ liệu. Việc sao lưu có thể do người dùng bấm nút hoặc do tác vụ nền gọi cùng lúc,
 * nên được bảo vệ bằng khóa để hai lần sao lưu (hoặc sao lưu và khôi phục) không chạy chồng lên nhau.
 */
public class BackupService {

    private static final Logger LOG = Logger.getLogger(BackupService.class.getName());
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss_SSS");
    private static final String AUTO_PREFIX = "tudong_";
    private static final String MANUAL_PREFIX = "thucong_";

    private final Database database;
    private final BackupDao backupDao;
    private final Path directory;
    private final int keepAutomatic;
    private final ReentrantLock lock = new ReentrantLock();

    /** Thông tin một tệp sao lưu trên đĩa. */
    public record Entry(Path file, long size, LocalDateTime modified, boolean automatic) {
    }

    public BackupService(Database database, BackupDao backupDao, Path directory, int keepAutomatic) {
        this.database = database;
        this.backupDao = backupDao;
        this.directory = directory;
        this.keepAutomatic = keepAutomatic;
    }

    public Path backupNow(User actor) {
        AccessPolicy.requireAdmin(actor);
        lock.lock();
        try {
            return writeBackup(MANUAL_PREFIX);
        } finally {
            lock.unlock();
        }
    }

    /** Được bộ lập lịch gọi. Nếu đang có thao tác khác giữ khóa thì bỏ qua lượt này thay vì chờ. */
    public void backupAutomatically() {
        if (!lock.tryLock()) {
            LOG.info("Bỏ qua lượt sao lưu tự động vì đang có thao tác sao lưu khác");
            return;
        }
        try {
            Path file = writeBackup(AUTO_PREFIX);
            LOG.info(() -> "Đã sao lưu tự động: " + file.getFileName());
            pruneOldBackups();
        } finally {
            lock.unlock();
        }
    }

    private Path writeBackup(String prefix) {
        BackupData data = database.inSnapshot(backupDao::exportAll);
        Path file = directory.resolve(prefix + STAMP.format(LocalDateTime.now()) + BackupFile.EXTENSION);
        BackupFile.write(data, file);
        return file;
    }

    /** Khôi phục trong một giao dịch: nếu lỗi giữa chừng, dữ liệu hiện tại vẫn còn nguyên. */
    public BackupData restore(User actor, Path file) {
        AccessPolicy.requireAdmin(actor);
        BackupData data = BackupFile.read(file);
        lock.lock();
        try {
            database.inTransaction(() -> backupDao.importAll(data));
        } finally {
            lock.unlock();
        }
        LOG.info(() -> "Đã khôi phục " + data.totalRows() + " bản ghi từ " + file.getFileName());
        return data;
    }

    public List<Entry> list() {
        if (Files.notExists(directory)) {
            return List.of();
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.filter(file -> file.getFileName().toString().endsWith(BackupFile.EXTENSION))
                    .map(BackupService::describe)
                    .sorted(Comparator.comparing(Entry::modified).reversed())
                    .toList();
        } catch (IOException e) {
            throw new BackupException("Không đọc được thư mục sao lưu", e);
        }
    }

    private static Entry describe(Path file) {
        try {
            LocalDateTime modified = LocalDateTime.ofInstant(
                    Files.getLastModifiedTime(file).toInstant(), ZoneId.systemDefault());
            return new Entry(file, Files.size(file), modified,
                    file.getFileName().toString().startsWith(AUTO_PREFIX));
        } catch (IOException e) {
            throw new BackupException("Không đọc được thông tin tệp " + file.getFileName(), e);
        }
    }

    private void pruneOldBackups() {
        list().stream().filter(Entry::automatic).skip(keepAutomatic).forEach(entry -> {
            try {
                Files.deleteIfExists(entry.file());
            } catch (IOException e) {
                LOG.log(Level.WARNING, "Không xóa được bản sao lưu cũ " + entry.file(), e);
            }
        });
    }
}
