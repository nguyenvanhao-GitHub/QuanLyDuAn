package vn.qlda.view.dialog;

import java.awt.Window;
import java.io.Serial;

import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import vn.qlda.controller.ProjectController;
import vn.qlda.model.Project;
import vn.qlda.model.ProjectStatus;
import vn.qlda.model.Role;
import vn.qlda.model.User;
import vn.qlda.view.component.CheckList;
import vn.qlda.view.component.DatePicker;

/** Hộp thoại tạo và sửa dự án. */
public final class ProjectDialog extends FormDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient ProjectController controller;
    private final transient Project project;
    private final JTextField code = new JTextField(30);
    private final JTextField name = new JTextField();
    private final JTextArea description = textArea(3);
    private final JComboBox<User> manager = new JComboBox<>();
    private final DatePicker start = new DatePicker("Ngày bắt đầu");
    private final DatePicker end = new DatePicker("Ngày kết thúc");
    private final JComboBox<ProjectStatus> status = new JComboBox<>(ProjectStatus.values());
    private final CheckList<User> members =
            new CheckList<>(user -> user.getFullName() + " (" + user.getRole().getLabel() + ")");

    public ProjectDialog(Window owner, ProjectController controller, Project project,
                         ProjectController.FormData data) {
        super(owner, project.isNew() ? "Thêm dự án" : "Sửa dự án", "Lưu");
        this.controller = controller;
        this.project = project;
        addRow("Mã dự án", code);
        addRow("Tên dự án", name);
        addRow("Mô tả", scroll(description, 380, 76));
        if (controller.actor().isAdmin()) {
            addRow("Người quản lý", manager);
        }
        addRow("Ngày bắt đầu", start);
        addRow("Ngày kết thúc", end);
        addRow("Trạng thái", status);
        addRow("Thành viên", scroll(members, 380, 140));
        fill(data);
    }

    private void fill(ProjectController.FormData data) {
        code.setText(project.getCode());
        name.setText(project.getName());
        description.setText(project.getDescription());
        data.users().stream().filter(user -> user.getRole() != Role.MEMBER).forEach(manager::addItem);
        data.users().stream().filter(user -> user.getId().equals(project.getManagerId()))
                .findFirst().ifPresent(manager::setSelectedItem);
        start.setDate(project.getStartDate());
        end.setDate(project.getEndDate());
        status.setSelectedItem(project.getStatus());
        members.setItems(data.users(), data.members().stream().map(User::getId).toList());
    }

    @Override
    protected void submit() {
        project.setCode(code.getText());
        project.setName(name.getText());
        project.setDescription(description.getText());
        project.setStartDate(start.getDate());
        project.setEndDate(end.getDate());
        project.setStatus((ProjectStatus) status.getSelectedItem());
        if (controller.actor().isAdmin() && manager.getSelectedItem() instanceof User chosen) {
            project.setManagerId(chosen.getId());
        }
        controller.save(project, members.checkedIds(), saved -> dispose(), this::fail);
    }
}
