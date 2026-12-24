package vn.qlda.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.io.File;
import java.io.Serial;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.filechooser.FileNameExtensionFilter;

import com.formdev.flatlaf.FlatClientProperties;

import vn.qlda.AppContext;
import vn.qlda.concurrent.BackgroundExecutor;
import vn.qlda.controller.ChatController;
import vn.qlda.controller.ProjectController;
import vn.qlda.controller.ReportController;
import vn.qlda.controller.SystemController;
import vn.qlda.controller.TaskController;
import vn.qlda.controller.UserController;
import vn.qlda.event.AppEvent;
import vn.qlda.model.Project;
import vn.qlda.model.User;
import vn.qlda.view.component.NavIcon;
import vn.qlda.view.component.Toast;
import vn.qlda.view.dialog.PasswordDialog;
import vn.qlda.view.panel.BasePanel;
import vn.qlda.view.panel.ChatPanel;
import vn.qlda.view.panel.DashboardPanel;
import vn.qlda.view.panel.PlanPanel;
import vn.qlda.view.panel.ProjectsPanel;
import vn.qlda.view.panel.ReportPanel;
import vn.qlda.view.panel.SystemPanel;
import vn.qlda.view.panel.TasksPanel;
import vn.qlda.view.panel.UsersPanel;

/** Cửa sổ chính: thanh điều hướng, tiêu đề, thông báo và vùng hiển thị các màn hình. */
public final class MainFrame extends JFrame implements AppWindow {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int REFRESH_DELAY_MS = 200;
    private static final int MAX_NOTIFICATIONS = 15;
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final transient AppContext context;
    private final transient Runnable onLogout;
    private final transient Runnable unsubscribe;
    private final User user;

    private final Map<BasePanel, JToggleButton> navigation = new LinkedHashMap<>();
    private final ButtonGroup navigationGroup = new ButtonGroup();
    private final JPanel navigationBar = new JPanel();
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final JLabel title = new JLabel();
    private final JLabel connection = new JLabel();
    private final JButton bell = new JButton("Thông báo");
    private final transient Deque<String> notifications = new ArrayDeque<>();
    private int unread;

    /** Gom nhiều sự kiện liên tiếp thành một lần tải lại. */
    private final Timer refreshTimer = new Timer(REFRESH_DELAY_MS, event -> refreshCurrent());
    private BasePanel current;

    public MainFrame(AppContext context, User user, Runnable onLogout) {
        super("Quản lý dự án");
        this.context = context;
        this.user = user;
        this.onLogout = onLogout;
        refreshTimer.setRepeats(false);
        content.setBackground(Theme.BACKGROUND);

        add(buildSidebar(), BorderLayout.WEST);
        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Theme.BACKGROUND);
        main.add(buildHeader(), BorderLayout.NORTH);
        main.add(content, BorderLayout.CENTER);
        add(main, BorderLayout.CENTER);
        buildPanels();

        this.unsubscribe = context.events().subscribe(event -> SwingUtilities.invokeLater(() -> handle(event)));
        updateConnection();
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent event) {
                exit();
            }
        });
        setMinimumSize(new Dimension(1040, 640));
        setSize(1240, 780);
        setLocationRelativeTo(null);
        show(navigation.keySet().iterator().next());
    }

    private void buildPanels() {
        BackgroundExecutor background = context.background();
        ProjectController projects =
                new ProjectController(background, user, context.projectService(), context.userService());
        TaskController tasks = new TaskController(background, user, context.taskService(), context.projectService());
        ReportController reports = new ReportController(background, user, context.reportService());
        ChatController chat = new ChatController(background, user, context.chatService(), context::client);

        TasksPanel tasksPanel = new TasksPanel(this, tasks, projects);
        addPanel(new DashboardPanel(this, reports), NavIcon.DASHBOARD);
        addPanel(new ProjectsPanel(this, projects, project -> openTasks(tasksPanel, project)), NavIcon.PROJECT);
        addPanel(tasksPanel, NavIcon.TASK);
        addPanel(new PlanPanel(this, tasks, projects), NavIcon.PLAN);
        addPanel(new ReportPanel(this, reports, projects), NavIcon.REPORT);
        addPanel(new ChatPanel(this, chat, projects), NavIcon.CHAT);
        if (user.isAdmin()) {
            addPanel(new UsersPanel(this, userController()), NavIcon.USERS);
            addPanel(new SystemPanel(this, new SystemController(context, user)), NavIcon.SYSTEM);
        }
    }

    private UserController userController() {
        return new UserController(context.background(), user, context.userService(), context.authService());
    }

    private void addPanel(BasePanel panel, NavIcon icon) {
        JToggleButton button = new JToggleButton(panel.title(), icon);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setIconTextGap(12);
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        button.putClientProperty(FlatClientProperties.STYLE,
                "background:#14312f; hoverBackground:#1c423f; pressedBackground:#235350;"
                        + "selectedBackground:#235350; selectedForeground:#ffffff; borderWidth:0; focusWidth:0;"
                        + "innerFocusWidth:0; arc:10; margin:9,12,9,12; foreground:#c9dad7;"
                        + "focusedBackground:#14312f");
        button.addActionListener(event -> show(panel));
        navigation.put(panel, button);
        navigationGroup.add(button);
        navigationBar.add(button);
        navigationBar.add(Box.createVerticalStrut(4));
        content.add(panel, panel.title());
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setBackground(Theme.SIDEBAR);
        sidebar.setPreferredSize(new Dimension(212, 0));
        sidebar.setBorder(BorderFactory.createEmptyBorder(20, 12, 14, 12));

        JLabel brand = new JLabel("Quản lý dự án");
        brand.setForeground(Color.WHITE);
        brand.setFont(Theme.font(Font.BOLD, 18f));
        brand.setBorder(BorderFactory.createEmptyBorder(0, 12, 22, 0));
        navigationBar.setLayout(new BoxLayout(navigationBar, BoxLayout.Y_AXIS));
        navigationBar.setOpaque(false);

        sidebar.add(brand, BorderLayout.NORTH);
        sidebar.add(navigationBar, BorderLayout.CENTER);
        sidebar.add(buildAccountButton(), BorderLayout.SOUTH);
        return sidebar;
    }

    private JButton buildAccountButton() {
        JButton account = new JButton("<html><b>" + user.getFullName().replace("<", "&lt;") + "</b><br>"
                + user.getRole().getLabel() + "</html>");
        account.setHorizontalAlignment(SwingConstants.LEFT);
        account.putClientProperty(FlatClientProperties.STYLE,
                "background:#14312f; hoverBackground:#1c423f; pressedBackground:#235350; foreground:#ffffff;"
                        + "borderWidth:0; focusWidth:0; innerFocusWidth:0; arc:10; margin:8,12,8,12;"
                        + "focusedBackground:#14312f");
        JPopupMenu menu = new JPopupMenu();
        JMenuItem password = new JMenuItem("Đổi mật khẩu...");
        password.addActionListener(event ->
                new PasswordDialog(this, userController(), () -> showInfo("Đã đổi mật khẩu")).open());
        JMenuItem logout = new JMenuItem("Đăng xuất");
        logout.addActionListener(event -> logout());
        menu.add(password);
        menu.add(logout);
        account.addActionListener(event -> menu.show(account, 0, -menu.getPreferredSize().height));
        return account;
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setBorder(BorderFactory.createEmptyBorder(18, 24, 12, 24));
        title.setFont(Theme.font(Font.BOLD, 22f));
        bell.addActionListener(event -> showNotifications());
        connection.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 14));
        JPanel right = new JPanel();
        right.setOpaque(false);
        right.setLayout(new BoxLayout(right, BoxLayout.X_AXIS));
        right.add(connection);
        right.add(bell);
        header.add(title, BorderLayout.WEST);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private void show(BasePanel panel) {
        current = panel;
        navigation.get(panel).setSelected(true);
        title.setText(panel.title());
        cards.show(content, panel.title());
        panel.refresh();
    }

    private void openTasks(TasksPanel panel, Project project) {
        panel.showProject(project);
        show(panel);
        panel.showProject(project);
    }

    private void refreshCurrent() {
        current.refresh();
    }

    /** Xử lý sự kiện nghiệp vụ và sự kiện mạng, luôn chạy trên EDT. */
    private void handle(AppEvent event) {
        navigation.keySet().forEach(panel -> panel.handle(event));
        switch (event.type()) {
            case DATA_CHANGED -> refreshTimer.restart();
            case NOTIFICATION -> {
                if (event.recipients().contains(user.getId())) {
                    notifyUser(event, event.content());
                }
            }
            case CHAT -> {
                boolean reading = current instanceof ChatPanel;
                if (!reading && !event.sender().equals(user.getFullName())) {
                    notifyUser(event, event.sender() + ": " + event.content());
                }
            }
            case CONNECTION -> updateConnection();
            default -> { }
        }
    }

    private void notifyUser(AppEvent event, String text) {
        notifications.addFirst(TIME.format(event.at()) + "  " + text);
        if (notifications.size() > MAX_NOTIFICATIONS) {
            notifications.removeLast();
        }
        unread++;
        bell.setText("Thông báo (" + unread + ")");
        Toast.info(this, text);
    }

    private void showNotifications() {
        JPopupMenu menu = new JPopupMenu();
        if (notifications.isEmpty()) {
            JMenuItem empty = new JMenuItem("Chưa có thông báo nào");
            empty.setEnabled(false);
            menu.add(empty);
        }
        notifications.forEach(text -> menu.add(new JMenuItem(text)));
        unread = 0;
        bell.setText("Thông báo");
        menu.show(bell, bell.getWidth() - menu.getPreferredSize().width, bell.getHeight() + 4);
    }

    private void updateConnection() {
        boolean online = context.client() != null && context.client().isOnline();
        connection.setText(online ? "Đã kết nối máy chủ" : "Đang kết nối lại...");
        connection.setForeground(online ? Theme.SUCCESS : Theme.WARNING);
    }

    @Override
    public JFrame frame() {
        return this;
    }

    @Override
    public void showInfo(String message) {
        Toast.info(this, message);
    }

    @Override
    public void showError(String message) {
        Toast.error(this, message);
    }

    @Override
    public boolean confirm(String question) {
        String html = "<html><body style='width:320px'>" + question.replace("&", "&amp;").replace("<", "&lt;")
                + "</body></html>";
        return JOptionPane.showConfirmDialog(this, html, "Xác nhận", JOptionPane.YES_NO_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.YES_OPTION;
    }

    @Override
    public Optional<Path> chooseSaveFile(String suggestedName, String extension, String description) {
        JFileChooser chooser = fileChooser(extension, description);
        chooser.setSelectedFile(new File(suggestedName + "." + extension));
        if (chooser.showSaveDialog(this) != JFileChooser.APPROVE_OPTION) {
            return Optional.empty();
        }
        Path file = chooser.getSelectedFile().toPath();
        if (!file.getFileName().toString().toLowerCase().endsWith("." + extension)) {
            file = file.resolveSibling(file.getFileName() + "." + extension);
        }
        if (Files.exists(file) && !confirm("Tệp \"" + file.getFileName() + "\" đã có. Ghi đè?")) {
            return Optional.empty();
        }
        return Optional.of(file);
    }

    @Override
    public Optional<Path> chooseOpenFile(String extension, String description) {
        JFileChooser chooser = fileChooser(extension, description);
        return chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION
                ? Optional.of(chooser.getSelectedFile().toPath()) : Optional.empty();
    }

    private static JFileChooser fileChooser(String extension, String description) {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileFilter(new FileNameExtensionFilter(description, extension));
        return chooser;
    }

    @Override
    public void logout() {
        closeWindow();
        context.background().submit(() -> {
            context.closeSession();
            return null;
        }, ignored -> onLogout.run(), error -> onLogout.run());
    }

    private void closeWindow() {
        unsubscribe.run();
        refreshTimer.stop();
        dispose();
    }

    private void exit() {
        closeWindow();
        // Đóng tài nguyên ngoài EDT để cửa sổ biến mất ngay; luồng thường giữ JVM sống tới khi xong
        new Thread(() -> {
            context.close();
            System.exit(0);
        }, "dong-ung-dung").start();
    }
}
