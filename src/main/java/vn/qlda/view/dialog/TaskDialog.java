package vn.qlda.view.dialog;

import java.awt.Window;
import java.io.Serial;
import java.util.function.Consumer;

import javax.swing.DefaultComboBoxModel;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import vn.qlda.controller.TaskController;
import vn.qlda.model.Priority;
import vn.qlda.model.Task;
import vn.qlda.model.User;
import vn.qlda.util.Formats;
import vn.qlda.view.component.CheckList;
import vn.qlda.view.component.DatePicker;

/** Hộp thoại tạo và sửa công việc, gồm phân công và công việc tiền nhiệm. */
public final class TaskDialog extends FormDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient TaskController controller;
    private final transient Task task;
    private final transient Consumer<String> onInfo;
    private final JTextField title = new JTextField(30);
    private final JTextArea description = textArea(3);
    private final JComboBox<Object> assignee = new JComboBox<>();
    private final JComboBox<Priority> priority = new JComboBox<>(Priority.values());
    private final DatePicker start = new DatePicker("Ngày bắt đầu");
    private final DatePicker due = new DatePicker("Hạn hoàn thành");
    private final CheckList<Task> predecessors =
            new CheckList<>(item -> item.getTitle() + " (đến " + Formats.date(item.getDueDate()) + ")");
    private final JCheckBox cascade = new JCheckBox("Tự dời các công việc phía sau nếu bị chồng lịch");

    public TaskDialog(Window owner, TaskController controller, Task task, TaskController.FormData data,
                      Consumer<String> onInfo) {
        super(owner, task.isNew() ? "Thêm công việc" : "Sửa công việc", "Lưu");
        this.controller = controller;
        this.task = task;
        this.onInfo = onInfo;
        addRow("Tên công việc", title);
        addRow("Mô tả", scroll(description, 380, 76));
        addRow("Giao cho", assignee);
        addRow("Ưu tiên", priority);
        addRow("Ngày bắt đầu", start);
        addRow("Hạn hoàn thành", due);
        addRow("Phải xong trước", scroll(predecessors, 380, 130));
        if (!task.isNew()) {
            addRow("", cascade);
        }
        fill(data);
    }

    private void fill(TaskController.FormData data) {
        title.setText(task.getTitle());
        description.setText(task.getDescription());
        DefaultComboBoxModel<Object> people = new DefaultComboBoxModel<>();
        people.addElement("(chưa phân công)");
        people.addAll(data.members());
        assignee.setModel(people);
        data.members().stream().filter(member -> member.getId().equals(task.getAssigneeId()))
                .findFirst().ifPresent(assignee::setSelectedItem);
        priority.setSelectedItem(task.getPriority());
        start.setDate(task.getStartDate());
        due.setDate(task.getDueDate());
        predecessors.setItems(data.projectTasks().stream().filter(item -> !item.equals(task)).toList(),
                data.predecessorIds());
    }

    @Override
    protected void submit() {
        task.setTitle(title.getText());
        task.setDescription(description.getText());
        task.setAssigneeId(assignee.getSelectedItem() instanceof User user ? user.getId() : null);
        task.setPriority((Priority) priority.getSelectedItem());
        task.setStartDate(start.getDate());
        task.setDueDate(due.getDate());
        controller.save(task, predecessors.checkedIds(), cascade.isSelected(), moved -> {
            dispose();
            if (moved > 0) {
                onInfo.accept("Đã lưu và dời lịch " + moved + " công việc phía sau");
            }
        }, this::fail);
    }
}
