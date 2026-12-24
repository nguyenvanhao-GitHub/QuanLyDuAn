package vn.qlda.controller;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import vn.qlda.concurrent.BackgroundExecutor;
import vn.qlda.model.ChatMessage;
import vn.qlda.model.User;
import vn.qlda.net.NotificationClient;
import vn.qlda.service.ChatService;

/** Điều khiển màn hình trao đổi. */
public class ChatController extends BaseController {

    private final ChatService chatService;
    private final Supplier<NotificationClient> client;

    public ChatController(BackgroundExecutor background, User actor, ChatService chatService,
                          Supplier<NotificationClient> client) {
        super(background, actor);
        this.chatService = chatService;
        this.client = client;
    }

    public void loadHistory(long projectId, Consumer<List<ChatMessage>> onSuccess, Consumer<String> onError) {
        run(() -> chatService.history(actor, projectId), onSuccess, onError);
    }

    /** Gửi qua Socket; máy chủ lưu lại rồi phát cho cả nhóm, kể cả người gửi. */
    public boolean send(long projectId, String text) {
        return client.get().sendChat(projectId, text);
    }

    public List<String> onlineUsers() {
        return client.get().onlineUsers();
    }

    public boolean isOnline() {
        return client.get().isOnline();
    }
}
