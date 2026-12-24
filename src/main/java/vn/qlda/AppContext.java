package vn.qlda;

import java.io.IOException;
import java.net.BindException;
import java.net.InetAddress;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import vn.qlda.concurrent.BackgroundExecutor;
import vn.qlda.concurrent.DeadlineWatcher;
import vn.qlda.concurrent.JobScheduler;
import vn.qlda.config.AppConfig;
import vn.qlda.dao.MessageDao;
import vn.qlda.dao.ProgressLogDao;
import vn.qlda.dao.ProjectDao;
import vn.qlda.dao.TaskDao;
import vn.qlda.dao.UserDao;
import vn.qlda.dao.jdbc.JdbcBackupDao;
import vn.qlda.dao.jdbc.JdbcMessageDao;
import vn.qlda.dao.jdbc.JdbcProgressLogDao;
import vn.qlda.dao.jdbc.JdbcProjectDao;
import vn.qlda.dao.jdbc.JdbcSessionDao;
import vn.qlda.dao.jdbc.JdbcTaskDao;
import vn.qlda.dao.jdbc.JdbcUserDao;
import vn.qlda.db.Database;
import vn.qlda.event.EventBus;
import vn.qlda.net.NotificationClient;
import vn.qlda.net.NotificationServer;
import vn.qlda.service.AuthService;
import vn.qlda.service.BackupService;
import vn.qlda.service.ChatService;
import vn.qlda.service.DataSeeder;
import vn.qlda.service.PasswordHasher;
import vn.qlda.service.ProjectService;
import vn.qlda.service.ReportService;
import vn.qlda.service.TaskService;
import vn.qlda.service.UserService;
import vn.qlda.service.UserSession;

/**
 * Nơi duy nhất tạo và nối các đối tượng của ứng dụng (composition root), đồng thời giữ vòng đời của các tài
 * nguyên dùng chung. Các lớp khác nhận phụ thuộc qua hàm khởi tạo nên thay thế được khi kiểm thử.
 */
public final class AppContext implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(AppContext.class.getName());
    private static final int MAX_CLIENTS = 100;

    private final AppConfig config;
    private final Database database;
    private final EventBus events = new EventBus();
    private final BackgroundExecutor background = new BackgroundExecutor();

    private final AuthService authService;
    private final UserService userService;
    private final ProjectService projectService;
    private final TaskService taskService;
    private final ReportService reportService;
    private final BackupService backupService;
    private final ChatService chatService;

    private NotificationServer server;
    private JobScheduler scheduler;
    private NotificationClient client;
    private UserSession session;
    private boolean closed;

    public AppContext(AppConfig config) {
        this.config = config;
        this.database = Database.open(config);

        UserDao userDao = new JdbcUserDao(database);
        ProjectDao projectDao = new JdbcProjectDao(database);
        TaskDao taskDao = new JdbcTaskDao(database);
        ProgressLogDao logDao = new JdbcProgressLogDao(database);
        MessageDao messageDao = new JdbcMessageDao(database);
        PasswordHasher hasher = new PasswordHasher(
                config.getInt("password.iterations", PasswordHasher.DEFAULT_ITERATIONS));

        this.authService = new AuthService(userDao, new JdbcSessionDao(database), hasher);
        this.userService = new UserService(database, userDao, hasher);
        this.projectService = new ProjectService(database, projectDao, taskDao, userDao, events);
        this.taskService = new TaskService(database, taskDao, projectDao, logDao, projectService, events);
        this.reportService = new ReportService(projectService, taskService);
        this.backupService = new BackupService(database, new JdbcBackupDao(database),
                Path.of(config.get("backup.dir", "backup")), config.getInt("backup.keep", 10));
        this.chatService = new ChatService(messageDao, projectService, authService);

        new DataSeeder(database, userDao, projectDao, taskDao, logDao, messageDao, hasher)
                .seedIfEmpty(config.getBoolean("db.seed.demo", true));
    }

    /** Khởi động các dịch vụ gắn với người dùng vừa đăng nhập. */
    public synchronized void openSession(UserSession newSession) {
        session = newSession;
        boolean mayRunServer = config.getBoolean("server.autostart", true) && isLocalServer();
        client = new NotificationClient(serverHost(), serverPort(), newSession.user(), newSession.token(), events,
                mayRunServer ? this::startServerIfAbsent : () -> { });
        client.start();

        scheduler = new JobScheduler();
        scheduler.every("Nhắc hạn", 2, config.getInt("deadline.check.seconds", 60), TimeUnit.SECONDS,
                new DeadlineWatcher(taskService, events, newSession.user()));
        int backupMinutes = config.getInt("backup.interval.minutes", 30);
        if (newSession.user().isAdmin() && backupMinutes > 0) {
            scheduler.every("Sao lưu tự động", backupMinutes, backupMinutes, TimeUnit.MINUTES,
                    backupService::backupAutomatically);
        }
    }

    /** Dừng các dịch vụ của phiên hiện tại; ứng dụng quay về màn hình đăng nhập. */
    public synchronized void closeSession() {
        if (session == null) {
            return;
        }
        scheduler.close();
        client.close();
        try {
            authService.logout(session);
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Không xóa được phiên trong CSDL", e);
        }
        session = null;
    }

    /**
     * Mở máy chủ ngay trong ứng dụng nếu chưa có ai mở. Được gọi trước mỗi lần kết nối, nên khi ứng dụng đang
     * giữ máy chủ bị tắt, một ứng dụng khác trên cùng máy sẽ tự tiếp quản.
     */
    public synchronized void startServerIfAbsent() {
        if (server != null || closed) {
            return;
        }
        try {
            InetAddress address = isLocalServer() ? InetAddress.getLoopbackAddress() : null;
            NotificationServer candidate = new NotificationServer(address, serverPort(), MAX_CLIENTS, chatService);
            candidate.start();
            server = candidate;
        } catch (BindException e) {
            LOG.fine("Đã có máy chủ thông báo đang chạy tại cổng " + serverPort());
        } catch (IOException e) {
            LOG.log(Level.WARNING, "Không mở được máy chủ thông báo", e);
        }
    }

    private boolean isLocalServer() {
        String host = serverHost();
        return host.equals("127.0.0.1") || host.equalsIgnoreCase("localhost");
    }

    private String serverHost() {
        return config.get("server.host", "127.0.0.1");
    }

    private int serverPort() {
        return config.getInt("server.port", 5599);
    }

    /** Đóng theo thứ tự ngược với lúc mở: ngừng nhận việc mới trước, đóng CSDL sau cùng. */
    @Override
    public synchronized void close() {
        closed = true;
        closeSession();
        if (server != null) {
            server.close();
        }
        background.close();
        database.close();
    }

    public synchronized NotificationServer server() {
        return server;
    }

    public synchronized NotificationClient client() {
        return client;
    }

    public Database database() {
        return database;
    }

    public EventBus events() {
        return events;
    }

    public BackgroundExecutor background() {
        return background;
    }

    public AuthService authService() {
        return authService;
    }

    public UserService userService() {
        return userService;
    }

    public ProjectService projectService() {
        return projectService;
    }

    public TaskService taskService() {
        return taskService;
    }

    public ReportService reportService() {
        return reportService;
    }

    public BackupService backupService() {
        return backupService;
    }

    public ChatService chatService() {
        return chatService;
    }
}
