package vn.qlda.view;

import java.awt.Color;
import java.awt.Font;
import java.awt.GraphicsEnvironment;
import java.util.Arrays;
import java.util.List;

import javax.swing.UIManager;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;

import vn.qlda.model.Priority;
import vn.qlda.model.ProjectStatus;
import vn.qlda.model.TaskStatus;
import vn.qlda.model.report.ProjectReport.Health;

/** Màu sắc, phông chữ và giao diện chung của ứng dụng. */
public final class Theme {

    public static final Color PRIMARY = new Color(0x0F766E);
    public static final Color SIDEBAR = new Color(0x14312F);
    public static final Color SIDEBAR_ACTIVE = new Color(0x235350);
    public static final Color SIDEBAR_TEXT = new Color(0xC9DAD7);
    public static final Color BACKGROUND = new Color(0xF4F6F5);
    public static final Color SURFACE = Color.WHITE;
    public static final Color BORDER = new Color(0xDBE2E0);
    public static final Color TRACK = new Color(0xE6EBE9);
    public static final Color TEXT = new Color(0x1D2B2A);
    public static final Color MUTED = new Color(0x566664);
    public static final Color DANGER = new Color(0xB9382C);
    public static final Color SUCCESS = new Color(0x2B8551);
    public static final Color WARNING = new Color(0xB2740A);
    public static final Color INFO = new Color(0x2C66C4);
    public static final Color NEUTRAL = new Color(0x7A8886);

    private static final int BASE_SIZE = 14;
    private static final List<String> PREFERRED_FONTS =
            List.of("Segoe UI", "SF Pro Text", "Noto Sans", "Roboto", "Arial");

    private Theme() {
    }

    public static void install() {
        FlatLaf.registerCustomDefaultsSource("theme");
        FlatLightLaf.setup();
        UIManager.put("defaultFont", new Font(chooseFont(), Font.PLAIN, BASE_SIZE));
        UIManager.put("OptionPane.yesButtonText", "Có");
        UIManager.put("OptionPane.noButtonText", "Không");
        UIManager.put("OptionPane.cancelButtonText", "Hủy");
        UIManager.put("OptionPane.okButtonText", "Đồng ý");
    }

    /** Chọn phông có sẵn trên máy và hiển thị tốt tiếng Việt. */
    private static String chooseFont() {
        List<String> installed = Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        return PREFERRED_FONTS.stream().filter(installed::contains).findFirst().orElse(Font.SANS_SERIF);
    }

    public static Font font(int style, float size) {
        return UIManager.getFont("defaultFont").deriveFont(style, size);
    }

    public static Color of(TaskStatus status) {
        return switch (status) {
            case TODO -> NEUTRAL;
            case IN_PROGRESS -> INFO;
            case REVIEW -> WARNING;
            case DONE -> SUCCESS;
        };
    }

    public static Color of(ProjectStatus status) {
        return switch (status) {
            case PLANNING -> INFO;
            case ACTIVE -> PRIMARY;
            case ON_HOLD -> WARNING;
            case COMPLETED -> SUCCESS;
        };
    }

    public static Color of(Priority priority) {
        return switch (priority) {
            case LOW -> NEUTRAL;
            case MEDIUM -> INFO;
            case HIGH -> WARNING;
            case URGENT -> DANGER;
        };
    }

    public static Color of(Health health) {
        return switch (health) {
            case NOT_STARTED -> NEUTRAL;
            case ON_TRACK -> SUCCESS;
            case AT_RISK -> WARNING;
            case LATE -> DANGER;
        };
    }

    /** Pha màu với nền trắng để có sắc nhạt cùng tông. */
    public static Color tint(Color color, double strength) {
        return new Color(mix(color.getRed(), strength), mix(color.getGreen(), strength),
                mix(color.getBlue(), strength));
    }

    private static int mix(int channel, double strength) {
        return (int) Math.round(255 - (255 - channel) * strength);
    }
}
