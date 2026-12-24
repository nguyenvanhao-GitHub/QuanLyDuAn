package vn.qlda.view.panel;

import java.awt.BorderLayout;
import java.io.Serial;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.FlatClientProperties;

import vn.qlda.controller.ProjectController;
import vn.qlda.model.Project;
import vn.qlda.model.ProjectStatus;
import vn.qlda.view.AppWindow;
import vn.qlda.view.component.DataTable;
import vn.qlda.view.component.ObjectTableModel.Column;
import vn.qlda.view.dialog.ProjectDialog;

/** Màn hình danh sách dự án. */
public final class ProjectsPanel extends BasePanel {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int DEFAULT_DURATION_DAYS = 30;

    private final transient ProjectController controller;
    private final transient Consumer<Project> onOpenTasks;
    private final JTextField search = new JTextField(24);
    private final JButton edit = button("Sửa", this::editSelected);
    private final JButton delete = button("Xóa", this::deleteSelected);
    private final JButton openTasks = button("Xem công việc", this::openSelected);
    private final DataTable<Project> table = new DataTable<>(List.of(
            new Column<>("Mã", String.class, 70, Project::getCode),
            new Column<>("Tên dự án", String.class, 280, Project::getName),
            new Column<>("Người quản lý", String.class, 160, Project::getManagerName),
            new Column<>("Bắt đầu", LocalDate.class, 105, Project::getStartDate),
            new Column<>("Kết thúc", LocalDate.class, 105, Project::getEndDate),
            new Column<>("Trạng thái", ProjectStatus.class, 140, Project::getStatus)));
    private transient List<Project> projects = List.of();

    public ProjectsPanel(AppWindow window, ProjectController controller, Consumer<Project> onOpenTasks) {
        super(window);
        this.controller = controller;
        this.onOpenTasks = onOpenTasks;
        search.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Tìm theo mã hoặc tên dự án");
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                applyFilter();
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                applyFilter();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                applyFilter();
            }
        });
        JButton add = primaryButton("Thêm dự án", this::addProject);
        add.setVisible(controller.canCreate());
        add(toolbar(leftRow(search), rightRow(openTasks, edit, delete, add)), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        table.setEmptyText("Chưa có dự án nào");
        table.onSelect(this::updateButtons);
        table.onDoubleClick(onOpenTasks);
        updateButtons();
    }

    @Override
    public String title() {
        return "Dự án";
    }

    @Override
    public void refresh() {
        controller.loadProjects(loaded -> {
            projects = loaded;
            applyFilter();
        }, window::showError);
    }

    private void applyFilter() {
        String keyword = search.getText().trim().toLowerCase(Locale.ROOT);
        table.setRows(projects.stream().filter(project -> project.toString().toLowerCase(Locale.ROOT)
                .contains(keyword)).toList());
        updateButtons();
    }

    private void updateButtons() {
        boolean manageable = table.selected().map(controller::canManage).orElse(false);
        edit.setEnabled(manageable);
        delete.setEnabled(manageable);
        openTasks.setEnabled(table.selected().isPresent());
    }

    private void addProject() {
        Project project = new Project();
        project.setManagerId(controller.actor().getId());
        project.setStartDate(LocalDate.now());
        project.setEndDate(LocalDate.now().plusDays(DEFAULT_DURATION_DAYS));
        openDialog(project);
    }

    private void editSelected() {
        table.selected().ifPresent(this::openDialog);
    }

    private void openSelected() {
        table.selected().ifPresent(onOpenTasks);
    }

    private void openDialog(Project project) {
        controller.loadForm(project, data -> {
            new ProjectDialog(window.frame(), controller, project, data).open();
            refresh();
        }, window::showError);
    }

    private void deleteSelected() {
        table.selected().ifPresent(project -> {
            if (window.confirm("Xóa dự án \"" + project.getName()
                    + "\" cùng toàn bộ công việc, lịch sử tiến độ và tin nhắn? Không thể hoàn tác.")) {
                controller.delete(project, () -> window.showInfo("Đã xóa dự án " + project.getCode()),
                        window::showError);
            }
        });
    }
}
