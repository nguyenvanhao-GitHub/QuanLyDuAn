package vn.qlda.view.dialog;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.io.Serial;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;

import vn.qlda.exception.ValidationException;
import vn.qlda.view.Theme;

/**
 * Khung hộp thoại nhập liệu: các dòng nhãn - ô nhập, vùng báo lỗi ngay trong hộp thoại, nút Lưu và Hủy.
 * Lớp con khai báo các ô nhập và cài đặt {@link #submit()}.
 */
abstract class FormDialog extends JDialog {

    @Serial
    private static final long serialVersionUID = 1L;
    private static final int MESSAGE_WIDTH = 380;

    private final JPanel form = new JPanel(new GridBagLayout());
    private final JLabel message = new JLabel(" ");
    private final JButton save;
    private int row;

    protected FormDialog(Window owner, String title, String saveText) {
        super(owner, title, ModalityType.APPLICATION_MODAL);
        save = new JButton(saveText);
        form.setBorder(BorderFactory.createEmptyBorder(18, 22, 4, 22));
        message.setForeground(Theme.DANGER);
        message.setBorder(BorderFactory.createEmptyBorder(4, 22, 4, 22));

        JButton cancel = new JButton("Hủy");
        cancel.addActionListener(event -> dispose());
        save.addActionListener(event -> trySubmit());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setBorder(BorderFactory.createEmptyBorder(4, 16, 16, 14));
        buttons.add(cancel);
        buttons.add(save);

        JPanel south = new JPanel(new BorderLayout());
        south.add(message, BorderLayout.CENTER);
        south.add(buttons, BorderLayout.SOUTH);
        add(form, BorderLayout.CENTER);
        add(south, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(save);
        getRootPane().registerKeyboardAction(event -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
    }

    /** Thu thập dữ liệu và gọi bộ điều khiển. Kết quả báo lại bằng {@link #dispose()} hoặc {@link #fail}. */
    protected abstract void submit();

    private void trySubmit() {
        clearMessage();
        save.setEnabled(false);
        try {
            submit();
        } catch (ValidationException e) {
            fail(e.getMessage());
        }
    }

    /** Hiện lỗi trong hộp thoại, giữ nguyên những gì người dùng đã nhập. */
    protected void fail(String text) {
        message.setText("<html><body style='width:" + MESSAGE_WIDTH + "px'>"
                + text.replace("&", "&amp;").replace("<", "&lt;") + "</body></html>");
        save.setEnabled(true);
        pack();
    }

    private void clearMessage() {
        message.setText(" ");
    }

    protected void hideSaveButton() {
        save.setVisible(false);
    }

    protected void addRow(String label, Component field) {
        JLabel caption = new JLabel(label);
        caption.setLabelFor(field);
        boolean tall = field instanceof JScrollPane;
        form.add(caption, constraints(0, 0, tall ? GridBagConstraints.NORTHWEST : GridBagConstraints.WEST, tall));
        form.add(field, constraints(1, 1, GridBagConstraints.WEST, tall));
        row++;
    }

    protected void addHint(String text) {
        JLabel hint = new JLabel(text);
        hint.setForeground(Theme.MUTED);
        hint.setFont(Theme.font(Font.PLAIN, 12.5f));
        form.add(hint, constraints(1, 1, GridBagConstraints.WEST, false));
        row++;
    }

    private GridBagConstraints constraints(int column, double weightX, int anchor, boolean tall) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridx = column;
        c.gridy = row;
        c.weightx = weightX;
        c.weighty = tall && column == 1 ? 1 : 0;
        c.anchor = anchor;
        c.fill = column == 0 ? GridBagConstraints.NONE : (tall ? GridBagConstraints.BOTH : GridBagConstraints.HORIZONTAL);
        c.insets = new Insets(5, 0, 5, column == 0 ? 16 : 0);
        return c;
    }

    protected static JScrollPane scroll(JComponent component, int width, int height) {
        JScrollPane pane = new JScrollPane(component);
        pane.setPreferredSize(new Dimension(width, height));
        return pane;
    }

    protected static JTextArea textArea(int rows) {
        JTextArea area = new JTextArea(rows, 30);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setMargin(new Insets(6, 8, 6, 8));
        return area;
    }

    /** Hiển thị hộp thoại ở giữa cửa sổ mẹ. */
    public void open() {
        pack();
        setMinimumSize(getSize());
        setLocationRelativeTo(getOwner());
        setVisible(true);
    }
}
