package vn.qlda.view.component;

import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import javax.swing.table.AbstractTableModel;

/** Mô hình bảng hiển thị danh sách đối tượng; mỗi cột được mô tả bằng một hàm lấy giá trị. */
public final class ObjectTableModel<T> extends AbstractTableModel {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Mô tả một cột. */
    public record Column<T>(String name, Class<?> type, int width, Function<T, Object> value) {
    }

    private final transient List<Column<T>> columns;
    private transient List<T> rows = new ArrayList<>();

    public ObjectTableModel(List<Column<T>> columns) {
        this.columns = columns;
    }

    public void setRows(List<T> newRows) {
        rows = new ArrayList<>(newRows);
        fireTableDataChanged();
    }

    public T rowAt(int index) {
        return rows.get(index);
    }

    public int indexOf(T row) {
        return rows.indexOf(row);
    }

    List<Column<T>> columns() {
        return columns;
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return columns.size();
    }

    @Override
    public String getColumnName(int column) {
        return columns.get(column).name();
    }

    @Override
    public Class<?> getColumnClass(int column) {
        return columns.get(column).type();
    }

    @Override
    public Object getValueAt(int row, int column) {
        return columns.get(column).value().apply(rows.get(row));
    }
}
