package vn.qlda.view.component;

import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.io.Serial;
import java.time.LocalDate;
import java.time.LocalDateTime;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

import vn.qlda.model.Priority;
import vn.qlda.model.ProjectStatus;
import vn.qlda.model.TaskStatus;
import vn.qlda.util.Formats;
import vn.qlda.view.Theme;

/** Các bộ vẽ ô bảng dùng chung: nhãn trạng thái, thanh tiến độ, ngày tháng. */
final class CellRenderers {

    private CellRenderers() {
    }

    static void install(JTable table) {
        TableCellRenderer header = table.getTableHeader().getDefaultRenderer();
        table.getTableHeader().setDefaultRenderer((t, value, selected, focused, row, column) -> {
            Component cell = header.getTableCellRendererComponent(t, value, selected, focused, row, column);
            if (cell instanceof JLabel label) {
                label.setHorizontalAlignment(Number.class.isAssignableFrom(t.getColumnClass(column))
                        ? SwingConstants.RIGHT : SwingConstants.LEFT);
            }
            return cell;
        });
        table.setDefaultRenderer(Object.class, new Text());
        table.setDefaultRenderer(Number.class, new NumberCell());
        table.setDefaultRenderer(LocalDate.class, new Text());
        table.setDefaultRenderer(LocalDateTime.class, new Text());
        table.setDefaultRenderer(DueDate.class, new DueDateCell());
        table.setDefaultRenderer(Percent.class, new ProgressCell());
        table.setDefaultRenderer(TaskStatus.class, new Badge());
        table.setDefaultRenderer(ProjectStatus.class, new Badge());
        table.setDefaultRenderer(Priority.class, new Badge());
    }

    /** Ô chữ thường, có khoảng đệm và không vẽ khung tiêu điểm. */
    private static class Text extends DefaultTableCellRenderer {
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, format(value), selected, false, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
            setToolTipText(getText().isEmpty() ? null : getText());
            return this;
        }

        private static Object format(Object value) {
            if (value instanceof LocalDate date) {
                return Formats.date(date);
            }
            if (value instanceof LocalDateTime dateTime) {
                return Formats.dateTime(dateTime);
            }
            return value;
        }
    }

    private static final class NumberCell extends Text {
        @Serial
        private static final long serialVersionUID = 1L;

        NumberCell() {
            setHorizontalAlignment(SwingConstants.RIGHT);
        }
    }

    private static final class DueDateCell extends Text {
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            DueDate due = (DueDate) value;
            super.getTableCellRendererComponent(table, due == null ? null : due.date(), selected, false, row, column);
            boolean late = due != null && due.overdue();
            setForeground(late ? Theme.DANGER : Theme.TEXT);
            setFont(table.getFont().deriveFont(late ? Font.BOLD : Font.PLAIN));
            if (late) {
                setToolTipText("Đã quá hạn");
            }
            return this;
        }
    }

    /** Nhãn bo tròn, chữ đậm trên nền nhạt cùng tông màu. */
    private static final class Badge extends DefaultTableCellRenderer {
        @Serial
        private static final long serialVersionUID = 1L;
        private Color color = Theme.NEUTRAL;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            if (value instanceof TaskStatus status) {
                color = Theme.of(status);
            } else if (value instanceof ProjectStatus status) {
                color = Theme.of(status);
            } else if (value instanceof Priority priority) {
                color = Theme.of(priority);
            }
            return this;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            if (isOpaque()) { // nền trùng nền bảng thì không tô, để giữ đường kẻ
                graphics.setColor(getBackground());
                graphics.fillRect(0, 0, getWidth(), getHeight());
            }
            Graphics2D g = Painting.smooth(graphics);
            try {
                g.setFont(Theme.font(Font.BOLD, 12f));
                int textWidth = g.getFontMetrics().stringWidth(getText());
                int height = 22;
                int y = (getHeight() - height) / 2;
                g.setColor(Theme.tint(color, 0.14));
                g.fillRoundRect(8, y, textWidth + 18, height, height, height);
                g.setColor(color.darker());
                g.drawString(getText(), 17, y + (height + g.getFontMetrics().getAscent()
                        - g.getFontMetrics().getDescent()) / 2);
            } finally {
                g.dispose();
            }
        }
    }

    private static final class ProgressCell extends DefaultTableCellRenderer {
        @Serial
        private static final long serialVersionUID = 1L;
        private int value;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object cell, boolean selected,
                                                       boolean focused, int row, int column) {
            super.getTableCellRendererComponent(table, null, selected, false, row, column);
            value = cell == null ? 0 : ((Percent) cell).value();
            return this;
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = Painting.smooth(graphics);
            try {
                g.setFont(Theme.font(Font.PLAIN, 13f));
                String text = value + "%";
                int labelWidth = g.getFontMetrics().stringWidth("100%");
                int width = getWidth() - labelWidth - 28;
                int y = getHeight() / 2 - 3;
                Painting.bar(g, 10, y, width, 6, value / 100.0, value >= 100 ? Theme.SUCCESS : Theme.PRIMARY);
                g.setColor(Theme.TEXT);
                g.drawString(text, getWidth() - 10 - g.getFontMetrics().stringWidth(text),
                        (getHeight() + g.getFontMetrics().getAscent() - g.getFontMetrics().getDescent()) / 2);
            } finally {
                g.dispose();
            }
        }
    }
}
