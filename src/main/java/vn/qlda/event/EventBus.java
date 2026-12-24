package vn.qlda.event;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Trục phát sự kiện theo mẫu Observer. Tầng nghiệp vụ phát sự kiện mà không cần biết ai đang lắng nghe
 * (giao diện, kết nối mạng...). {@link CopyOnWriteArrayList} cho phép đăng ký, hủy đăng ký ngay trong
 * lúc một luồng khác đang phát.
 */
public final class EventBus {

    private static final Logger LOG = Logger.getLogger(EventBus.class.getName());

    private final List<Consumer<AppEvent>> listeners = new CopyOnWriteArrayList<>();

    /** Đăng ký lắng nghe; chạy {@link Runnable} trả về để hủy đăng ký. */
    public Runnable subscribe(Consumer<AppEvent> listener) {
        listeners.add(listener);
        return () -> listeners.remove(listener);
    }

    /** Lỗi của một người nghe không được làm ảnh hưởng những người nghe còn lại. */
    public void publish(AppEvent event) {
        for (Consumer<AppEvent> listener : listeners) {
            try {
                listener.accept(event);
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Lỗi khi xử lý sự kiện " + event.type(), e);
            }
        }
    }
}
