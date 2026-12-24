package vn.qlda.event;

import java.time.LocalDateTime;
import java.util.Set;

/**
 * Sự kiện phát sinh trong ứng dụng.
 *
 * @param type       loại sự kiện
 * @param projectId  dự án liên quan, {@link #ALL_PROJECTS} nếu không gắn với dự án nào
 * @param sender     tên người gây ra sự kiện
 * @param content    nội dung
 * @param recipients người nhận đích danh, rỗng nghĩa là mọi người
 * @param at         thời điểm
 * @param remote     {@code true} nếu nhận từ máy khác qua mạng
 */
public record AppEvent(EventType type, long projectId, String sender, String content,
                       Set<Long> recipients, LocalDateTime at, boolean remote) {

    /** Mã dự án mang nghĩa "danh sách dự án thay đổi". */
    public static final long ALL_PROJECTS = 0;

    public static AppEvent dataChanged(long projectId, String sender) {
        return new AppEvent(EventType.DATA_CHANGED, projectId, sender, "", Set.of(), LocalDateTime.now(), false);
    }

    public static AppEvent notification(long projectId, String sender, String content, Set<Long> recipients) {
        return new AppEvent(EventType.NOTIFICATION, projectId, sender, content, Set.copyOf(recipients),
                LocalDateTime.now(), false);
    }
}
