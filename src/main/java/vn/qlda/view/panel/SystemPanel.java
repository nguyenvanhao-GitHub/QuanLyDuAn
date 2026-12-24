package vn.qlda.view.panel;

import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.io.Serial;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Timer;

import vn.qlda.controller.SystemController;
import vn.qlda.service.BackupService;
import vn.qlda.view.AppWindow;
import vn.qlda.view.Theme;
import vn.qlda.view.component.DataTable;
import vn.qlda.view.component.ObjectTableModel.Column;
import vn.qlda.view.component.StatCard;

/** Màn hình hệ thống: sao lưu, khôi phục, trạng thái kết nối. Chỉ dành cho quản trị viên. */
public final class SystemPanel extends BasePanel {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int STATUS_INTERVAL_MS = 2_000;

    private final transient SystemController controller;
    private final StatCard pool = new StatCard("Kết nối CSDL (bận / đã mở / tối đa)");
    private final StatCard server = new StatCard("Máy chủ thông báo");
    private final StatCard memory = new StatCard("Bộ nhớ đang dùng");
    private final JButton restoreSelected = button("Khôi phục bản đã chọn", this::restoreSelected);
    private final DataTable<BackupService.Entry> backups = new DataTable<>(List.of(
            new Column<>("Tệp", String.class, 300, entry -> entry.file().getFileName().toString()),
            new Column<>("Thời điểm", LocalDateTime.class, 150, BackupService.Entry::modified),
            new Column<>("Loại", String.class, 100, entry -> entry.automatic() ? "Tự động" : "Thủ công"),
            new Column<>("Dung lượng (KB)", Number.class, 110, entry -> Math.max(1, entry.size() / 1024))));

    public SystemPanel(AppWindow window, SystemController controller) {
        super(window);
        this.controller = controller;
        add(row(new GridLayout(1, 3, 14, 0), pool, server, memory), BorderLayout.NORTH);

        JPanel center = row(new BorderLayout(0, 10));
        center.add(toolbar(leftRow(mutedLabel("Bản sao lưu chứa cả mật khẩu đã băm, hãy cất ở nơi an toàn.")),
                rightRow(restoreSelected, button("Khôi phục từ tệp...", this::restoreFromFile),
                        primaryButton("Sao lưu ngay", this::backup))), BorderLayout.NORTH);
        center.add(new JScrollPane(backups), BorderLayout.CENTER);
        add(center, BorderLayout.CENTER);
        backups.setEmptyText("Chưa có bản sao lưu nào");
        backups.onSelect(() -> restoreSelected.setEnabled(backups.selected().isPresent()));
        restoreSelected.setEnabled(false);

        Timer timer = new Timer(STATUS_INTERVAL_MS, event -> loadStatus());
        addHierarchyListener(event -> {
            if (isShowing()) {
                timer.start();
            } else {
                timer.stop();
            }
        });
    }

    @Override
    public String title() {
        return "Hệ thống";
    }

    @Override
    public void refresh() {
        controller.loadBackups(backups::setRows, window::showError);
        loadStatus();
    }

    private void loadStatus() {
        controller.loadStatus(status -> {
            pool.setValue(status.pool().inUse() + " / " + status.pool().total() + " / " + status.pool().max(),
                    Theme.TEXT);
            server.setValue(status.serverHere() ? status.clients() + " máy trạm" : "Ở ứng dụng khác", Theme.TEXT);
            memory.setValue(status.usedMemoryMb() + " MB", Theme.TEXT);
        }, window::showError);
    }

    private void backup() {
        controller.backupNow(file -> {
            window.showInfo("Đã tạo bản sao lưu trong thư mục " + file.getParent().getFileName());
            refresh();
        }, window::showError);
    }

    private void restoreSelected() {
        backups.selected().ifPresent(entry -> restore(entry.file()));
    }

    private void restoreFromFile() {
        window.chooseOpenFile("bak", "Bản sao lưu (*.bak)").ifPresent(this::restore);
    }

    private void restore(Path file) {
        if (window.confirm("Thay toàn bộ dữ liệu hiện tại bằng bản \"" + file.getFileName()
                + "\"? Mọi người dùng sẽ phải đăng nhập lại.")) {
            controller.restore(file, data -> window.logout(), window::showError);
        }
    }
}
