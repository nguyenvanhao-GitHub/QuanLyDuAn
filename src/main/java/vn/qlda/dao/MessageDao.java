package vn.qlda.dao;

import java.util.List;

import vn.qlda.model.ChatMessage;

/** Truy cập bảng {@code messages}. */
public interface MessageDao {

    ChatMessage insert(ChatMessage message);

    /** Các tin nhắn mới nhất, xếp từ cũ đến mới. */
    List<ChatMessage> findRecent(long projectId, int limit);
}
