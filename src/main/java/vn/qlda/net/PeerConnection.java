package vn.qlda.net;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.Socket;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Một đầu của kết nối TCP, dùng chung cho máy chủ và máy trạm.
 *
 * <p>Việc đọc do luồng gọi {@link #receive()} đảm nhiệm, việc ghi do một luồng riêng lấy dần từ hàng đợi
 * (mẫu Producer - Consumer). Nhờ đó {@link #send} không bao giờ chặn: đầu bên kia chậm hay treo cũng không
 * kéo chậm những người khác. Hàng đợi có giới hạn; khi đầy thì kết nối bị coi là quá chậm và bị đóng.</p>
 */
final class PeerConnection implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(PeerConnection.class.getName());
    private static final int QUEUE_CAPACITY = 256;

    private final Socket socket;
    private final DataInputStream in;
    private final DataOutputStream out;
    private final BlockingQueue<Message> outgoing = new ArrayBlockingQueue<>(QUEUE_CAPACITY);
    private final AtomicBoolean closed = new AtomicBoolean();
    private final Thread writer;

    PeerConnection(Socket socket, String name) throws IOException {
        this.socket = socket;
        socket.setTcpNoDelay(true);
        this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.out = new DataOutputStream(new BufferedOutputStream(socket.getOutputStream()));
        this.writer = new Thread(this::writeLoop, name + "-ghi");
        this.writer.setDaemon(true);
    }

    void start() {
        writer.start();
    }

    /** Thời gian tối đa {@link #receive()} được phép chờ dữ liệu. */
    void setReadTimeout(int millis) throws IOException {
        socket.setSoTimeout(millis);
    }

    Message receive() throws IOException {
        return MessageCodec.read(in);
    }

    /** Xếp thông điệp vào hàng đợi gửi; trả về {@code false} nếu kết nối đã đóng hoặc quá chậm. */
    boolean send(Message message) {
        if (closed.get()) {
            return false;
        }
        if (!outgoing.offer(message)) {
            LOG.warning(() -> "Đóng kết nối quá chậm " + socket.getRemoteSocketAddress());
            close();
            return false;
        }
        return true;
    }

    private void writeLoop() {
        try {
            while (!closed.get()) {
                MessageCodec.write(out, outgoing.take());
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt(); // close() yêu cầu dừng
        } catch (IOException e) {
            LOG.log(Level.FINE, "Ngừng ghi vì mất kết nối", e);
        } finally {
            close();
        }
    }

    /** Gửi ngay thông điệp cuối cùng trước khi đóng, bỏ qua hàng đợi. Chỉ dùng khi chưa {@link #start()}. */
    void sendDirect(Message message) throws IOException {
        MessageCodec.write(out, message);
    }

    /** Đóng Socket làm luồng đọc đang chờ thoát ra với ngoại lệ, còn {@code interrupt} đánh thức luồng ghi. */
    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            writer.interrupt();
            try {
                socket.close();
            } catch (IOException e) {
                LOG.log(Level.FINE, "Lỗi khi đóng Socket", e);
            }
        }
    }
}
