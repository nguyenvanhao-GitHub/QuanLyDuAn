package vn.qlda;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.CountDownLatch;
import java.util.logging.FileHandler;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import vn.qlda.config.AppConfig;
import vn.qlda.controller.LoginController;
import vn.qlda.view.LoginFrame;
import vn.qlda.view.MainFrame;
import vn.qlda.view.Theme;

/**
 * Điểm khởi động. Chạy không tham số để mở giao diện; thêm {@code --server} để chỉ chạy máy chủ thông báo
 * (dùng khi triển khai trong mạng nội bộ).
 */
public final class App {

    private static final Logger LOG = Logger.getLogger(App.class.getName());
    private static final Path CONFIG_FILE = Path.of("config", "app.properties");
    private static final int LOG_BYTES = 1_000_000;
    private static final int LOG_FILES = 5;

    private App() {
    }

    public static void main(String[] args) {
        setUpLogging();
        Thread.setDefaultUncaughtExceptionHandler((thread, error) ->
                LOG.log(Level.SEVERE, "Lỗi chưa được xử lý ở luồng " + thread.getName(), error));
        if (args.length > 0 && "--server".equals(args[0])) {
            runServer();
        } else {
            runDesktop();
        }
    }

    private static void setUpLogging() {
        try {
            Files.createDirectories(Path.of("logs"));
            Handler file = new FileHandler("logs/ung-dung.%u.%g.log", LOG_BYTES, LOG_FILES, true);
            file.setEncoding("UTF-8");
            file.setFormatter(new SimpleFormatter());
            Logger.getLogger("").addHandler(file);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Không mở được tệp nhật ký, chỉ ghi ra màn hình", e);
        }
    }

    private static void runDesktop() {
        SwingUtilities.invokeLater(Theme::install);
        try {
            // Mở CSDL ở luồng chính, không chặn EDT
            AppContext context = new AppContext(AppConfig.load(CONFIG_FILE));
            SwingUtilities.invokeLater(() -> showLogin(context));
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Không khởi động được", e);
            SwingUtilities.invokeLater(() -> {
                JOptionPane.showMessageDialog(null, "Không khởi động được ứng dụng.\n" + e.getMessage()
                        + "\nHãy kiểm tra tệp config/app.properties.", "Quản lý dự án", JOptionPane.ERROR_MESSAGE);
                System.exit(1);
            });
        }
    }

    private static void showLogin(AppContext context) {
        LoginController controller = new LoginController(context.background(), context.authService());
        new LoginFrame(controller, session -> {
            context.openSession(session);
            new MainFrame(context, session.user(), () -> showLogin(context)).setVisible(true);
        }).setVisible(true);
    }

    private static void runServer() {
        AppContext context = new AppContext(AppConfig.load(CONFIG_FILE));
        context.startServerIfAbsent();
        if (context.server() == null) {
            LOG.severe("Không mở được cổng. Có thể một máy chủ khác đang chạy.");
            context.close();
            System.exit(1);
        }
        CountDownLatch stopped = new CountDownLatch(1);
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            context.close();
            stopped.countDown();
        }, "dung-may-chu"));
        LOG.info("Máy chủ đang chạy ở cổng " + context.server().port() + ". Nhấn Ctrl+C để dừng.");
        try {
            stopped.await();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
