package vn.qlda.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import vn.qlda.exception.ProtocolException;

class MessageCodecTest {

    private static DataInputStream input(byte[] bytes) {
        return new DataInputStream(new ByteArrayInputStream(bytes));
    }

    @Test
    @DisplayName("Ghi nhiều thông điệp liền nhau rồi đọc lại đúng ranh giới")
    void roundTrips() throws IOException {
        Message first = new Message(MessageType.CHAT, 5, "An", "Xin chào, tiến độ thế nào?", Set.of(1L, 2L), 99);
        Message second = new Message(MessageType.PING, 0, null, null, Set.of(), 1);
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(buffer);
        MessageCodec.write(out, first);
        MessageCodec.write(out, second);
        DataInputStream in = input(buffer.toByteArray());
        assertEquals(first, MessageCodec.read(in));
        assertEquals(second, MessageCodec.read(in));
        assertThrows(EOFException.class, () -> MessageCodec.read(in));
    }

    @Test
    @DisplayName("Từ chối khung quá lớn, độ dài âm, loại lạ và khung thiếu dữ liệu")
    void rejectsMalformedFrames() {
        assertThrows(ProtocolException.class, () -> MessageCodec.read(input(new byte[]{127, 0, 0, 0})));
        assertThrows(ProtocolException.class, () -> MessageCodec.read(input(new byte[]{-1, 0, 0, 0})));
        assertThrows(ProtocolException.class, () -> MessageCodec.read(input(new byte[]{0, 0, 0, 1, 99})));
        assertThrows(ProtocolException.class, () -> MessageCodec.read(input(new byte[]{0, 0, 0, 2, 1, 0})));
    }
}
