package vn.qlda.net;

/** Loại thông điệp trong giao thức giữa máy trạm và máy chủ. */
public enum MessageType {
    /** Máy trạm gửi mã phiên để xác thực. */
    AUTH,
    AUTH_OK,
    AUTH_FAILED,
    /** Tin nhắn trao đổi trong dự án. */
    CHAT,
    /** Dữ liệu dự án đã thay đổi. */
    DATA_CHANGED,
    /** Thông báo gửi đích danh. */
    NOTIFICATION,
    /** Danh sách người đang trực tuyến. */
    PRESENCE,
    /** Nhịp tim giữ kết nối. */
    PING,
    PONG,
    /** Máy chủ từ chối một yêu cầu. */
    ERROR
}
