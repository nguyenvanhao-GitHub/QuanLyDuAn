package vn.qlda.view.component;

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;

import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.TableColumn;

import vn.qlda.view.Theme;

/** Bảng dữ liệu của ứng dụng: sắp xếp được, giữ dòng đang chọn khi tải lại, có lời nhắn khi trống. */
public final class DataTable<T> extends JTable {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient ObjectTableModel<T> model;
    private String emptyText = "Chưa có dữ liệu";

    public DataTable(List<ObjectTableModel.Column<T>> columns) {
        super(new ObjectTableModel<>(columns));
        @SuppressWarnings("unchecked")
        ObjectTableModel<T> typed = (ObjectTableModel<T>) getModel();
        this.model = typed;
        setAutoCreateRowSorter(true);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setFillsViewportHeight(true);
        setShowVerticalLines(false);
        getTableHeader().setReorderingAllowed(false);
        CellRenderers.install(this);
        for (int i = 0; i < columns.size(); i++) {
            TableColumn column = getColumnModel().getColumn(i);
            column.setPreferredWidth(columns.get(i).width());
        }
    }

    public void setEmptyText(String text) {
        emptyText = text;
        repaint();
    }

    public void setRows(List<T> rows) {
        Optional<T> selected = selected();
        model.setRows(rows);
        selected.map(model::indexOf).filter(index -> index >= 0).ifPresent(index -> {
            int view = convertRowIndexToView(index);
            setRowSelectionInterval(view, view);
        });
    }

    public Optional<T> selected() {
        int row = getSelectedRow();
        return row < 0 ? Optional.empty() : Optional.of(model.rowAt(convertRowIndexToModel(row)));
    }

    public void onSelect(Runnable listener) {
        getSelectionModel().addListSelectionListener(event -> {
            if (!event.getValueIsAdjusting()) {
                listener.run();
            }
        });
    }

    public void onDoubleClick(Consumer<T> action) {
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent event) {
                if (event.getClickCount() == 2 && rowAtPoint(event.getPoint()) >= 0) {
                    selected().ifPresent(action);
                }
            }
        });
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return new Dimension(super.getPreferredScrollableViewportSize().width, getRowHeight() * 5);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (getRowCount() > 0) {
            return;
        }
        Graphics2D g = Painting.smooth(graphics);
        try {
            g.setColor(Theme.MUTED);
            g.setFont(Theme.font(Font.PLAIN, 14f));
            int width = g.getFontMetrics().stringWidth(emptyText);
            g.drawString(emptyText, (getWidth() - width) / 2, Math.min(getHeight() / 2, 90));
        } finally {
            g.dispose();
        }
    }
}
