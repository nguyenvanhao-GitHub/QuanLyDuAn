package vn.qlda.view.component;

import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JCheckBox;
import javax.swing.JList;
import javax.swing.ListSelectionModel;

import vn.qlda.model.BaseEntity;

/** Danh sách đánh dấu chọn nhiều mục, dùng được cả chuột lẫn phím cách. */
public final class CheckList<T extends BaseEntity> extends JList<T> {

    @Serial
    private static final long serialVersionUID = 1L;

    private final DefaultListModel<T> items = new DefaultListModel<>();
    private final Set<Long> checked = new LinkedHashSet<>();

    public CheckList(Function<T, String> label) {
        setModel(items);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setVisibleRowCount(5);
        setCellRenderer((list, value, index, selected, focused) -> {
            JCheckBox box = new JCheckBox(label.apply(value), checked.contains(value.getId()));
            box.setOpaque(true);
            box.setBackground(selected ? list.getSelectionBackground() : list.getBackground());
            box.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
            return box;
        });
        addMouseListener(new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent event) {
                int index = locationToIndex(event.getPoint());
                if (index >= 0 && getCellBounds(index, index).contains(event.getPoint())) {
                    toggle(index);
                }
            }
        });
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent event) {
                if (event.getKeyCode() == KeyEvent.VK_SPACE && getSelectedIndex() >= 0) {
                    toggle(getSelectedIndex());
                }
            }
        });
    }

    private void toggle(int index) {
        Long id = items.get(index).getId();
        if (!checked.remove(id)) {
            checked.add(id);
        }
        repaint();
    }

    public void setItems(List<T> values, Collection<Long> checkedIds) {
        items.clear();
        items.addAll(values);
        checked.clear();
        checked.addAll(checkedIds);
    }

    public Set<Long> checkedIds() {
        return new LinkedHashSet<>(checked);
    }
}
