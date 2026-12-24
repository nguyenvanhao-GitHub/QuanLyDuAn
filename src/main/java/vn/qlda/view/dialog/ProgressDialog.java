package vn.qlda.view.dialog;

import java.awt.BorderLayout;
import java.awt.Font;
import java.awt.Window;
import java.io.Serial;
import java.time.LocalDateTime;
import java.util.List;

import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.SpinnerNumberModel;

import vn.qlda.controller.TaskController;
import vn.qlda.model.ProgressLog;
import vn.qlda.model.Task;
import vn.qlda.view.Theme;
import vn.qlda.view.component.DataTable;
import vn.qlda.view.component.ObjectTableModel.Column;
import vn.qlda.view.component.Percent;

/** Hộp thoại cập nhật tiến độ, kèm lịch sử các lần cập nhật trước. */
public final class ProgressDialog extends FormDialog {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient TaskController controller;
    private final transient Task task;
    private final JSlider slider = new JSlider(0, 100);
    private final JSpinner spinner = new JSpinner(new SpinnerNumberModel(0, 0, 100, 5));
    private final JTextArea note = textArea(2);
    private final DataTable<ProgressLog> history = new DataTable<>(List.of(
            new Column<>("Thời điểm", LocalDateTime.class, 150, ProgressLog::getCreatedAt),
            new Column<>("Người cập nhật", String.class, 130, ProgressLog::getUserName),
            new Column<>("Tiến độ", Percent.class, 110, log -> new Percent(log.getProgress())),
            new Column<>("Ghi chú", String.class, 230, ProgressLog::getNote)));

    public ProgressDialog(Window owner, TaskController controller, Task task, boolean editable) {
        super(owner, editable ? "Cập nhật tiến độ" : "Lịch sử tiến độ", "Cập nhật");
        this.controller = controller;
        this.task = task;
        JLabel title = new JLabel(task.getTitle());
        title.setFont(Theme.font(Font.BOLD, 14f));
        addRow("Công việc", title);
        if (editable) {
            addRow("Tiến độ (%)", progressInput());
            addRow("Ghi chú", scroll(note, 620, 60));
        } else {
            hideSaveButton();
        }
        addRow("Lịch sử", scroll(history, 620, 210));
        history.setEmptyText("Chưa có lần cập nhật nào");
        controller.loadHistory(task, history::setRows, this::fail);
    }

    private JPanel progressInput() {
        slider.setValue(task.getProgress());
        spinner.setValue(task.getProgress());
        slider.addChangeListener(event -> spinner.setValue(slider.getValue()));
        spinner.addChangeListener(event -> slider.setValue((Integer) spinner.getValue()));
        JPanel panel = new JPanel(new BorderLayout(12, 0));
        panel.add(slider, BorderLayout.CENTER);
        panel.add(spinner, BorderLayout.EAST);
        return panel;
    }

    @Override
    protected void submit() {
        controller.reportProgress(task, slider.getValue(), note.getText(), saved -> dispose(), this::fail);
    }
}
