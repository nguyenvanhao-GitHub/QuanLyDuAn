package vn.qlda.net;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

import vn.qlda.exception.ProtocolException;

/**
 * Mã hóa và giải mã thông điệp.
 *
 * <p>TCP là luồng byte không có ranh giới, nên mỗi thông điệp được đóng khung bằng 4 byte độ dài đứng trước.
 * Cố ý không dùng {@code ObjectInputStream} trên đường mạng: giải tuần tự dữ liệu từ nguồn không tin cậy có
 * thể dẫn tới thực thi mã độc. Độ dài khung bị giới hạn để máy lạ không thể làm cạn bộ nhớ.</p>
 */
public final class MessageCodec {

    static final int MAX_FRAME = 64 * 1024;
    private static final int MAX_RECIPIENTS = 1000;
    private static final MessageType[] TYPES = MessageType.values();

    private MessageCodec() {
    }

    public static void write(DataOutputStream out, Message message) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        DataOutputStream body = new DataOutputStream(buffer);
        body.writeByte(message.type().ordinal());
        body.writeLong(message.projectId());
        body.writeUTF(message.sender());
        body.writeUTF(message.text());
        body.writeLong(message.timestamp());
        body.writeShort(message.recipients().size());
        for (long id : message.recipients()) {
            body.writeLong(id);
        }
        if (buffer.size() > MAX_FRAME) {
            throw new ProtocolException("Thông điệp quá dài: " + buffer.size() + " byte");
        }
        out.writeInt(buffer.size());
        buffer.writeTo(out);
        out.flush();
    }

    /** Đọc một thông điệp; ném {@link EOFException} khi đầu bên kia đóng kết nối. */
    public static Message read(DataInputStream in) throws IOException {
        int length = in.readInt();
        if (length <= 0 || length > MAX_FRAME) {
            throw new ProtocolException("Độ dài khung không hợp lệ: " + length);
        }
        byte[] frame = new byte[length];
        in.readFully(frame);
        try (DataInputStream body = new DataInputStream(new ByteArrayInputStream(frame))) {
            int type = body.readUnsignedByte();
            if (type >= TYPES.length) {
                throw new ProtocolException("Loại thông điệp không hợp lệ: " + type);
            }
            long projectId = body.readLong();
            String sender = body.readUTF();
            String text = body.readUTF();
            long timestamp = body.readLong();
            int count = body.readUnsignedShort();
            if (count > MAX_RECIPIENTS) {
                throw new ProtocolException("Quá nhiều người nhận: " + count);
            }
            Set<Long> recipients = new HashSet<>();
            for (int i = 0; i < count; i++) {
                recipients.add(body.readLong());
            }
            return new Message(TYPES[type], projectId, sender, text, recipients, timestamp);
        } catch (EOFException e) {
            throw new ProtocolException("Khung dữ liệu bị thiếu");
        }
    }
}
