package vn.qlda.view.component;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Insets;
import java.io.Serial;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.time.YearMonth;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

import com.formdev.flatlaf.FlatClientProperties;

import vn.qlda.exception.ValidationException;
import vn.qlda.util.Formats;
import vn.qlda.view.Theme;

/** Ô nhập ngày: gõ trực tiếp dd/MM/yyyy hoặc chọn trên lịch. */
public final class DatePicker extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final String[] WEEKDAYS = {"T2", "T3", "T4", "T5", "T6", "T7", "CN"};

    private final String fieldName;
    private final JTextField text = new JTextField(10);
    private final JPopupMenu popup = new JPopupMenu();
    private YearMonth shown = YearMonth.now();

    public DatePicker(String fieldName) {
        super(new BorderLayout());
        this.fieldName = fieldName;
        setOpaque(false);
        JButton open = new JButton("Lịch");
        open.setMargin(new Insets(2, 8, 2, 8));
        open.setFocusable(false);
        open.addActionListener(event -> openCalendar());
        text.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, "dd/mm/yyyy");
        text.putClientProperty(FlatClientProperties.TEXT_FIELD_TRAILING_COMPONENT, open);
        add(text);
    }

    public void setDate(LocalDate date) {
        text.setText(Formats.date(date));
    }

    /** Trả về {@code null} nếu bỏ trống; ném {@link ValidationException} nếu ngày không có thật. */
    public LocalDate getDate() {
        String value = text.getText().trim();
        if (value.isEmpty()) {
            return null;
        }
        try {
            return LocalDate.parse(value, Formats.DATE);
        } catch (DateTimeException e) {
            throw new ValidationException(fieldName + " không hợp lệ, hãy nhập dạng ngày/tháng/năm (ví dụ 05/09/2026).", e);
        }
    }

    @Override
    public void setEnabled(boolean enabled) {
        super.setEnabled(enabled);
        text.setEnabled(enabled);
    }

    private LocalDate currentOrToday() {
        try {
            LocalDate date = getDate();
            return date == null ? LocalDate.now() : date;
        } catch (ValidationException e) {
            return LocalDate.now();
        }
    }

    private void openCalendar() {
        if (!isEnabled()) {
            return;
        }
        shown = YearMonth.from(currentOrToday());
        rebuild();
        popup.show(this, 0, getHeight());
    }

    private void rebuild() {
        popup.removeAll();
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        panel.add(monthBar(), BorderLayout.NORTH);
        panel.add(dayGrid(), BorderLayout.CENTER);
        popup.add(panel);
        popup.pack();
        popup.revalidate();
    }

    private JPanel monthBar() {
        JPanel bar = new JPanel(new BorderLayout());
        bar.add(monthButton("<", -1), BorderLayout.WEST);
        JLabel title = new JLabel("Tháng " + shown.getMonthValue() + "/" + shown.getYear(), SwingConstants.CENTER);
        title.setFont(Theme.font(Font.BOLD, 14f));
        bar.add(title, BorderLayout.CENTER);
        bar.add(monthButton(">", 1), BorderLayout.EAST);
        return bar;
    }

    private JButton monthButton(String label, int step) {
        JButton button = new JButton(label);
        button.setMargin(new Insets(2, 10, 2, 10));
        button.addActionListener(event -> {
            shown = shown.plusMonths(step);
            rebuild();
        });
        return button;
    }

    private JPanel dayGrid() {
        JPanel grid = new JPanel(new GridLayout(0, 7, 2, 2));
        for (String weekday : WEEKDAYS) {
            JLabel label = new JLabel(weekday, SwingConstants.CENTER);
            label.setForeground(Theme.MUTED);
            grid.add(label);
        }
        int blanks = shown.atDay(1).getDayOfWeek().getValue() - 1;
        for (int i = 0; i < blanks; i++) {
            grid.add(new JLabel());
        }
        LocalDate selected = currentOrToday();
        for (int day = 1; day <= shown.lengthOfMonth(); day++) {
            LocalDate date = shown.atDay(day);
            JButton button = new JButton(String.valueOf(day));
            button.setMargin(new Insets(3, 0, 3, 0));
            button.setPreferredSize(new Dimension(36, 28));
            button.putClientProperty(FlatClientProperties.BUTTON_TYPE,
                    date.equals(selected) ? null : FlatClientProperties.BUTTON_TYPE_BORDERLESS);
            button.addActionListener(event -> {
                setDate(date);
                popup.setVisible(false);
            });
            grid.add(button);
        }
        return grid;
    }
}
