package vn.qlda.model;

import java.io.Serial;
import java.time.LocalDateTime;

/** Tin nhắn trao đổi trong phạm vi một dự án. */
public class ChatMessage extends BaseEntity {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long projectId;
    private Long senderId;
    private String senderName;
    private String content;
    private LocalDateTime sentAt;

    public ChatMessage() {
    }

    public ChatMessage(Long projectId, Long senderId, String senderName, String content, LocalDateTime sentAt) {
        this.projectId = projectId;
        this.senderId = senderId;
        this.senderName = senderName;
        this.content = content;
        this.sentAt = sentAt;
    }

    public Long getProjectId() {
        return projectId;
    }

    public void setProjectId(Long projectId) {
        this.projectId = projectId;
    }

    public Long getSenderId() {
        return senderId;
    }

    public void setSenderId(Long senderId) {
        this.senderId = senderId;
    }

    public String getSenderName() {
        return senderName;
    }

    public void setSenderName(String senderName) {
        this.senderName = senderName;
    }

    public String getContent() {
        return content;
    }

    public void setContent(String content) {
        this.content = content;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public void setSentAt(LocalDateTime sentAt) {
        this.sentAt = sentAt;
    }
}
