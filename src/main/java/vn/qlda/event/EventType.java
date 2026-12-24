package vn.qlda.event;

/** Loại sự kiện nghiệp vụ. */
public enum EventType {
    /** Dữ liệu của một dự án thay đổi, màn hình liên quan cần tải lại. */
    DATA_CHANGED,
    /** Thông báo gửi đích danh cho một số người. */
    NOTIFICATION,
    /** Có tin nhắn mới trong dự án. */
    CHAT,
    /** Danh sách người đang trực tuyến thay đổi. */
    PRESENCE,
    /** Trạng thái kết nối tới máy chủ thông báo thay đổi. */
    CONNECTION
}
