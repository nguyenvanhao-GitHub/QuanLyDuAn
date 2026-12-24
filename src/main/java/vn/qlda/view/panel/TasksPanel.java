package vn.qlda.view.panel;

import java.awt.BorderLayout;
import java.io.Serial;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.FlatClientProperties;

import vn.qlda.controller.ProjectController;
import vn.qlda.controller.TaskController;
import vn.qlda.io.TaskCsvReader;
import vn.qlda.model.Priority;
import vn.qlda.model.Project;
import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;
import vn.qlda.model.TaskStatus;
import vn.qlda.view.AppWindow;
import vn.qlda.view.component.DataTable;
import vn.qlda.view.component.DueDate;
import vn.qlda.view.component.ObjectTableModel.Column;
import vn.qlda.view.component.Percent;
import vn.qlda.view.component.ProjectCombo;
import vn.qlda.view.dialog.ProgressDialog;
import vn.qlda.view.dialog.TaskDialog;

/** Màn hình phân công công việc và cập nhật tiến độ. */
public final class TasksPanel extends BasePanel {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int SEARCH_DELAY_MS = 250;
    private static final int MAX_ERRORS_SHOWN = 5;

    private final transient TaskController tasks;
    private final transient ProjectController projects;
    private final ProjectCombo project = new ProjectCombo("Tất cả dự án", this::reload);
    private final JComboBox<Object> status = new JComboBox<>();
    private final JCheckBox mine = new JCheckBox("Việc của tôi");
    private final JCheckBox overdue = new JCheckBox("Quá hạn");
    private final JTextField search = new JTextField(16);
    private final Timer searchDelay = new Timer(SEARCH_DELAY_MS, event -> reload());
    private final JButton progress = button("Cập nhật tiến độ", this::openProgress);
    private final JButton edit = button("Sửa", this::editSelected);
    private final JButton delete = button("Xóa", this::deleteSelected);
    private final JButton csv = button("Nhập từ CSV", this::showCsvMenu);
    private final JButton add = primaryButton("Thêm công việc", this::addTask);
    private final DataTable<Task> table = new DataTable<>(List.of(
            new Column<>("Dự án", String.class, 74, Task::getProjectCode),
            new Column<>("Công việc", String.class, 208, Task::getTitle),
            new Column<>("Người thực hiện", String.class, 140, Task::getAssigneeName),
            new Column<>("Ưu tiên", Priority.class, 108, Task::getPriority),
            new Column<>("Trạng thái", TaskStatus.class, 122, Task::getStatus),
            new Column<>("Bắt đầu", LocalDate.class, 102, Task::getStartDate),
            new Column<>("Hạn", DueDate.class, 102,
                    task -> new DueDate(task.getDueDate(), task.isOverdue(LocalDate.now()))),
            new Column<>("Tiến độ", Percent.class, 122, task -> new Percent(task.getProgress()))));

    public TasksPanel(AppWindow window, TaskController tasks, ProjectController projects) {
        super(window);
        this.tasks = tasks;
        this.projects = projects;
        buildFilters();
        JPanel header = row(new BorderLayout(0, 10));
        header.add(leftRow(project, status, search, mine, overdue), BorderLayout.NORTH);
        header.add(toolbar(leftRow(progress, edit, delete), rightRow(csv, add)), BorderLayout.SOUTH);
        add(header, BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        table.setEmptyText("Không có công việc phù hợp");
        table.onSelect(this::updateButtons);
        table.onDoubleClick(task -> openProgress());
        updateButtons();
    }

    private void buildFilters() {
        DefaultComboBoxModel<Object> model = new DefaultComboBoxModel<>();
        model.addElement("Mọi trạng thái");
        model.addAll(List.of(TaskStatus.values()));
        status.setModel(model);
        status.addActionListener(event -> reload());
        mine.setOpaque(false);
        mine.addActionListener(event -> reload());
        overdue.setOpaque(false);
        overdue.addActionListener(event -> reload());
        search.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "Tìm công việc");
        searchDelay.setRepeats(false);
        search.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent event) {
                searchDelay.restart(); // chờ gõ xong mới truy vấn
            }

            @Override
            public void removeUpdate(DocumentEvent event) {
                searchDelay.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent event) {
                searchDelay.restart();
            }
        });
    }

    @Override
    public String title() {
        return "Công việc";
    }

    public void showProject(Project target) {
        project.select(target);
    }

    @Override
    public void refresh() {
        projects.loadProjects(loaded -> {
            project.setProjects(loaded);
            reload();
        }, window::showError);
    }

    private void reload() {
        Project chosen = project.selectedProject();
        TaskFilter filter = new TaskFilter(chosen == null ? null : chosen.getId(),
                mine.isSelected() ? tasks.actor().getId() : null,
                status.getSelectedItem() instanceof TaskStatus value ? value : null,
                search.getText(), overdue.isSelected());
        tasks.search(filter, rows -> {
            table.setRows(rows);
            updateButtons();
        }, window::showError);
    }

    private Optional<Project> projectOf(Task task) {
        for (int i = 0; i < project.getItemCount(); i++) {
            Project item = project.getItemAt(i);
            if (item != null && item.getId().equals(task.getProjectId())) {
                return Optional.of(item);
            }
        }
        return Optional.empty();
    }

    private void updateButtons() {
        Optional<Task> selected = table.selected();
        boolean manageable = selected.flatMap(this::projectOf).map(projects::canManage).orElse(false);
        edit.setEnabled(manageable);
        delete.setEnabled(manageable);
        progress.setEnabled(selected.isPresent());
        progress.setText(selected.isPresent() && !canReport(selected.get()) ? "Xem lịch sử" : "Cập nhật tiến độ");

        Project chosen = project.selectedProject();
        boolean canAdd = chosen != null && projects.canManage(chosen);
        add.setVisible(projects.canCreate());
        csv.setVisible(projects.canCreate());
        add.setEnabled(canAdd);
        csv.setEnabled(canAdd);
        String hint = canAdd ? null : "Hãy chọn một dự án do bạn quản lý";
        add.setToolTipText(hint);
        csv.setToolTipText(hint);
    }

    private boolean canReport(Task task) {
        return projectOf(task).map(owner -> tasks.canReport(owner, task)).orElse(false);
    }

    private void openProgress() {
        table.selected().ifPresent(task -> {
            new ProgressDialog(window.frame(), tasks, task, canReport(task)).open();
            reload();
        });
    }

    private void addTask() {
        Project chosen = project.selectedProject();
        LocalDate today = LocalDate.now();
        Task task = new Task();
        task.setProjectId(chosen.getId());
        LocalDate start = today.isBefore(chosen.getStartDate()) || today.isAfter(chosen.getEndDate())
                ? chosen.getStartDate() : today;
        task.setStartDate(start);
        task.setDueDate(start);
        openDialog(task);
    }

    private void editSelected() {
        table.selected().ifPresent(this::openDialog);
    }

    private void openDialog(Task task) {
        tasks.loadForm(task, data -> {
            new TaskDialog(window.frame(), tasks, task, data, window::showInfo).open();
            reload();
        }, window::showError);
    }

    private void deleteSelected() {
        table.selected().ifPresent(task -> {
            if (window.confirm("Xóa công việc \"" + task.getTitle() + "\" và lịch sử tiến độ của nó?")) {
                tasks.delete(task, () -> window.showInfo("Đã xóa công việc"), window::showError);
            }
        });
    }

    private void showCsvMenu() {
        JMenuItem choose = new JMenuItem("Chọn tệp để nhập...");
        choose.addActionListener(event -> importCsv());
        JMenuItem template = new JMenuItem("Lưu tệp mẫu...");
        template.addActionListener(event -> saveTemplate());
        JPopupMenu menu = new JPopupMenu();
        menu.add(choose);
        menu.add(template);
        menu.show(csv, 0, csv.getHeight());
    }

    private void importCsv() {
        Optional<Path> file = window.chooseOpenFile("csv", "Bảng tính CSV (*.csv)");
        file.ifPresent(path -> tasks.importCsv(project.selectedProject().getId(), path, this::showImportResult,
                window::showError));
    }

    private void showImportResult(TaskCsvReader.Result result) {
        List<String> errors = result.errors();
        if (errors.isEmpty()) {
            window.showInfo("Đã nhập " + result.tasks().size() + " công việc");
            return;
        }
        String shown = String.join("; ", errors.subList(0, Math.min(MAX_ERRORS_SHOWN, errors.size())));
        window.showError("Chưa nhập công việc nào vì tệp có " + errors.size() + " dòng lỗi. " + shown);
    }

    private void saveTemplate() {
        Project chosen = project.selectedProject();
        window.chooseSaveFile("mau-cong-viec", "csv", "Bảng tính CSV (*.csv)").ifPresent(path ->
                tasks.writeTemplate(chosen, path, () -> window.showInfo("Đã lưu tệp mẫu " + path.getFileName()),
                        window::showError));
    }
}
