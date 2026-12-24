package vn.qlda.view.component;

import java.awt.Component;
import java.awt.Dimension;
import java.io.Serial;
import java.util.List;

import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;

import vn.qlda.model.Project;

/** Hộp chọn dự án, giữ nguyên lựa chọn khi danh sách được tải lại. */
public final class ProjectCombo extends JComboBox<Project> {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final int WIDTH = 270;

    private final boolean allowAll;
    private boolean loading;

    /** @param allText nhãn của mục "tất cả", hoặc {@code null} nếu bắt buộc chọn một dự án */
    public ProjectCombo(String allText, Runnable onChange) {
        this.allowAll = allText != null;
        setPreferredSize(new Dimension(WIDTH, getPreferredSize().height));
        setRenderer(new DefaultListCellRenderer() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value,
                                                                   int index, boolean selected, boolean focused) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);
                if (value == null) {
                    label.setText(allowAll ? allText : "Chưa có dự án");
                }
                return label;
            }
        });
        addActionListener(event -> {
            if (!loading) {
                onChange.run();
            }
        });
    }

    public void setProjects(List<Project> projects) {
        Project previous = selectedProject();
        DefaultComboBoxModel<Project> model = new DefaultComboBoxModel<>();
        if (allowAll) {
            model.addElement(null);
        }
        model.addAll(projects);
        loading = true;
        try {
            setModel(model);
            int index = previous == null ? -1 : model.getIndexOf(previous);
            setSelectedIndex(index >= 0 ? index : (model.getSize() > 0 ? 0 : -1));
        } finally {
            loading = false;
        }
    }

    public Project selectedProject() {
        return (Project) getSelectedItem();
    }

    public void select(Project project) {
        setSelectedItem(project);
    }
}
