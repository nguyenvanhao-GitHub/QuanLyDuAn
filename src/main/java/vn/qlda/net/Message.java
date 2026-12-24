package vn.qlda.net;

import java.util.Set;

/** Một thông điệp trong giao thức. Bất biến nên truyền giữa các luồng không cần khóa. */
public record Message(MessageType type, long projectId, String sender, String text,
                      Set<Long> recipients, long timestamp) {

    public Message {
        sender = sender == null ? "" : sender;
        text = text == null ? "" : text;
        recipients = Set.copyOf(recipients);
    }

    public static Message of(MessageType type, String text) {
        return new Message(type, 0, "", text, Set.of(), System.currentTimeMillis());
    }

    public static Message of(MessageType type, long projectId, String text, Set<Long> recipients) {
        return new Message(type, projectId, "", text, recipients, System.currentTimeMillis());
    }
}
