package vn.qlda.controller;

import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;

import vn.qlda.AppContext;
import vn.qlda.db.ConnectionPool;
import vn.qlda.model.BackupData;
import vn.qlda.model.User;
import vn.qlda.net.NotificationServer;
import vn.qlda.service.BackupService;

/** Điều khiển màn hình hệ thống: sao lưu, khôi phục và theo dõi trạng thái. */
public class SystemController extends BaseController {

    /** Trạng thái tức thời của hệ thống. */
    public record Status(ConnectionPool.Stats pool, boolean serverHere, int clients, long usedMemoryMb) {
    }

    private final AppContext context;

    public SystemController(AppContext context, User actor) {
        super(context.background(), actor);
        this.context = context;
    }

    public void loadBackups(Consumer<List<BackupService.Entry>> onSuccess, Consumer<String> onError) {
        run(() -> context.backupService().list(), onSuccess, onError);
    }

    public void backupNow(Consumer<Path> onSuccess, Consumer<String> onError) {
        run(() -> context.backupService().backupNow(actor), onSuccess, onError);
    }

    public void restore(Path file, Consumer<BackupData> onSuccess, Consumer<String> onError) {
        run(() -> context.backupService().restore(actor, file), onSuccess, onError);
    }

    public void loadStatus(Consumer<Status> onSuccess, Consumer<String> onError) {
        run(() -> {
            NotificationServer server = context.server();
            Runtime runtime = Runtime.getRuntime();
            long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024 * 1024);
            return new Status(context.database().poolStats(), server != null,
                    server == null ? 0 : server.clientCount(), usedMb);
        }, onSuccess, onError);
    }
}
