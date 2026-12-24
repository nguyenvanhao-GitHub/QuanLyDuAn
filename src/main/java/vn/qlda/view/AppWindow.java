package vn.qlda.view;

import java.nio.file.Path;
import java.util.Optional;

import javax.swing.JFrame;

/** Những gì các màn hình con cần từ cửa sổ chính, để chúng không phụ thuộc trực tiếp vào {@link MainFrame}. */
public interface AppWindow {

    JFrame frame();

    void showInfo(String message);

    void showError(String message);

    boolean confirm(String question);

    /** Hỏi nơi lưu tệp; hỏi lại trước khi ghi đè. */
    Optional<Path> chooseSaveFile(String suggestedName, String extension, String description);

    Optional<Path> chooseOpenFile(String extension, String description);

    /** Quay về màn hình đăng nhập. */
    void logout();
}
