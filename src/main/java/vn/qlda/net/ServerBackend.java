package vn.qlda.net;

import java.util.Optional;
import java.util.Set;

import vn.qlda.model.ChatMessage;
import vn.qlda.model.User;

/** Những gì máy chủ Socket cần từ tầng nghiệp vụ. Nhờ giao diện này, tầng mạng kiểm thử được độc lập. */
public interface ServerBackend {

    Optional<User> authenticate(String token);

    /** Những người được nhận tin của dự án; ném ngoại lệ nếu người gửi không tham gia dự án. */
    Set<Long> audience(User sender, long projectId);

    ChatMessage saveChat(User sender, long projectId, String content);
}
