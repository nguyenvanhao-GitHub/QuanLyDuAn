package vn.qlda.view.component;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.io.Serial;

import javax.swing.JLabel;

import vn.qlda.view.Theme;

/** Ô số liệu lớn trên màn hình tổng quan và báo cáo. */
public final class StatCard extends Card {

    @Serial
    private static final long serialVersionUID = 1L;

    private final JLabel value = new JLabel("-");

    public StatCard(String caption) {
        ((BorderLayout) getLayout()).setVgap(2);
        JLabel label = new JLabel(caption);
        label.setForeground(Theme.MUTED);
        value.setFont(Theme.font(Font.BOLD, 28f));
        add(label, BorderLayout.NORTH);
        add(value, BorderLayout.CENTER);
    }

    public void setValue(Object text, Color color) {
        value.setText(String.valueOf(text));
        value.setForeground(color);
    }
}
