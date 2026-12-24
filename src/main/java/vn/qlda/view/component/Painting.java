package vn.qlda.view.component;

import java.awt.Color;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Toolkit;
import java.util.Map;

import vn.qlda.view.Theme;

/** Các thao tác vẽ Java2D dùng chung. */
public final class Painting {

    private Painting() {
    }

    /** Tạo bản sao ngữ cảnh vẽ có khử răng cưa. Nơi gọi phải {@code dispose()}. */
    public static Graphics2D smooth(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        Object desktopHints = Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
        if (desktopHints instanceof Map<?, ?> hints) {
            g.addRenderingHints(hints);
        } else {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        }
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return g;
    }

    public static void bar(Graphics2D g, int x, int y, int width, int height, double ratio, Color color) {
        if (width <= 0) {
            return;
        }
        g.setColor(Theme.TRACK);
        g.fillRoundRect(x, y, width, height, height, height);
        int filled = (int) Math.round(width * Math.min(1, Math.max(0, ratio)));
        if (filled > 0) {
            g.setColor(color);
            g.fillRoundRect(x, y, Math.max(filled, height), height, height, height);
        }
    }

    /** Cắt bớt chữ và thêm dấu ba chấm nếu không đủ chỗ. */
    public static String fit(FontMetrics metrics, String text, int width) {
        if (metrics.stringWidth(text) <= width) {
            return text;
        }
        String result = text;
        while (!result.isEmpty() && metrics.stringWidth(result + "…") > width) {
            result = result.substring(0, result.length() - 1);
        }
        return result.stripTrailing() + "…";
    }
}
