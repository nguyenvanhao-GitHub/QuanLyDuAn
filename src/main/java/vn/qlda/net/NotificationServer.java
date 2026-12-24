package vn.qlda.net;

import java.io.EOFException;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Collectors;

import vn.qlda.event.AppEvent;
import vn.qlda.exception.AppException;
import vn.qlda.model.ChatMessage;
import vn.qlda.model.User;

/**
 * Máy chủ TCP phát thông báo và tin nhắn theo thời gian thực.
 *
 * <p>Một luồng chuyên nhận kết nối; mỗi máy trạm được phục vụ bởi một luồng trong bể. Số máy trạm đồng thời
 * bị giới hạn bằng {@link Semaphore}. Tập máy trạm là một tập đồng thời, nên việc phát tin không cần khóa và
 * do đó không thể xảy ra khóa chết.</p>
 */
public final class NotificationServer implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(NotificationServer.class.getName());
    private static final int AUTH_TIMEOUT_MS = 5_000;
    private static final int IDLE_TIMEOUT_MS = 45_000;
    private static final int BACKLOG = 50;

    private final InetAddress bindAddress;
    private final int requestedPort;
    private final ServerBackend backend;
    private final Semaphore slots;
    private final Set<ClientSession> clients = ConcurrentHashMap.newKeySet();
    private final AtomicInteger threadNumber = new AtomicInteger();
    private final ExecutorService workers;

    private volatile ServerSocket serverSocket;
    private volatile boolean running;

    /** @param bindAddress địa chỉ lắng nghe; {@code null} nghĩa là mọi giao diện mạng */
    public NotificationServer(InetAddress bindAddress, int port, int maxClients, ServerBackend backend) {
        this.bindAddress = bindAddress;
        this.requestedPort = port;
        this.backend = backend;
        this.slots = new Semaphore(maxClients);
        this.workers = Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task, "may-chu-" + threadNumber.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    /** Mở cổng và bắt đầu nhận kết nối. Ném {@link java.net.BindException} nếu cổng đang được dùng. */
    public void start() throws IOException {
        ServerSocket socket = new ServerSocket();
        try {
            socket.bind(new InetSocketAddress(bindAddress, requestedPort), BACKLOG);
        } catch (IOException e) {
            socket.close();
            workers.shutdown();
            throw e;
        }
        serverSocket = socket;
        running = true;
        workers.execute(this::acceptLoop);
        LOG.info(() -> "Máy chủ thông báo lắng nghe tại " + socket.getLocalSocketAddress());
    }

    public int port() {
        return serverSocket.getLocalPort();
    }

    public int clientCount() {
        return clients.size();
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket socket = serverSocket.accept();
                if (slots.tryAcquire()) {
                    workers.execute(() -> serve(socket));
                } else {
                    LOG.warning("Từ chối kết nối vì đã đủ số máy trạm");
                    socket.close();
                }
            } catch (IOException e) {
                if (running) {
                    LOG.log(Level.WARNING, "Lỗi khi nhận kết nối", e);
                }
            }
        }
    }

    /** Toàn bộ vòng đời của một máy trạm: xác thực, phục vụ, dọn dẹp. */
    private void serve(Socket socket) {
        try (socket; PeerConnection connection = new PeerConnection(socket, Thread.currentThread().getName())) {
            connection.setReadTimeout(AUTH_TIMEOUT_MS);
            Optional<User> user = authenticate(connection);
            if (user.isEmpty()) {
                connection.sendDirect(Message.of(MessageType.AUTH_FAILED, "Phiên làm việc không hợp lệ"));
                return;
            }
            connection.setReadTimeout(IDLE_TIMEOUT_MS);
            connection.start();
            ClientSession session = new ClientSession(user.get(), connection);
            connection.send(Message.of(MessageType.AUTH_OK, user.get().getFullName()));
            clients.add(session);
            broadcastPresence();
            try {
                readLoop(session);
            } finally {
                clients.remove(session);
                broadcastPresence();
            }
        } catch (EOFException | SocketTimeoutException e) {
            LOG.log(Level.FINE, "Máy trạm ngắt kết nối", e);
        } catch (IOException e) {
            if (running) {
                LOG.log(Level.INFO, "Kết nối kết thúc: " + e.getMessage());
            }
        } catch (RuntimeException e) {
            LOG.log(Level.WARNING, "Lỗi khi phục vụ máy trạm", e);
        } finally {
            slots.release();
        }
    }

    private Optional<User> authenticate(PeerConnection connection) throws IOException {
        Message first = connection.receive();
        return first.type() == MessageType.AUTH ? backend.authenticate(first.text()) : Optional.empty();
    }

    private void readLoop(ClientSession session) throws IOException {
        while (running) {
            Message message = session.connection().receive();
            try {
                handle(session, message);
            } catch (AppException e) {
                // Yêu cầu không hợp lệ (sai quyền, tin quá dài...) không làm mất kết nối
                session.connection().send(Message.of(MessageType.ERROR, e.getMessage()));
            }
        }
    }

    private void handle(ClientSession session, Message message) {
        switch (message.type()) {
            case PING -> session.connection().send(Message.of(MessageType.PONG, ""));
            case CHAT -> {
                ChatMessage saved = backend.saveChat(session.user(), message.projectId(), message.text());
                Set<Long> audience = backend.audience(session.user(), message.projectId());
                broadcast(stamped(session, message, saved.getContent()), inAudience(audience));
            }
            case DATA_CHANGED -> {
                Predicate<ClientSession> receivers = message.projectId() == AppEvent.ALL_PROJECTS
                        ? target -> true
                        : inAudience(backend.audience(session.user(), message.projectId()));
                broadcast(stamped(session, message, ""), receivers.and(target -> target != session));
            }
            case NOTIFICATION -> {
                Set<Long> audience = backend.audience(session.user(), message.projectId());
                broadcast(stamped(session, message, message.text()),
                        target -> message.recipients().contains(target.user().getId())
                                && audience.contains(target.user().getId()));
            }
            default -> session.connection().send(Message.of(MessageType.ERROR, "Yêu cầu không được hỗ trợ"));
        }
    }

    private static Predicate<ClientSession> inAudience(Set<Long> audience) {
        return target -> target.user().isAdmin() || audience.contains(target.user().getId());
    }

    /** Tên người gửi luôn do máy chủ điền theo phiên đã xác thực, máy trạm không thể mạo danh. */
    private static Message stamped(ClientSession session, Message message, String text) {
        return new Message(message.type(), message.projectId(), session.user().getFullName(), text,
                message.recipients(), System.currentTimeMillis());
    }

    private void broadcast(Message message, Predicate<ClientSession> filter) {
        for (ClientSession client : clients) {
            if (filter.test(client)) {
                client.connection().send(message);
            }
        }
    }

    private void broadcastPresence() {
        String names = clients.stream().map(client -> client.user().getFullName())
                .distinct().sorted().collect(Collectors.joining("\n"));
        broadcast(Message.of(MessageType.PRESENCE, names), client -> true);
    }

    /** Dừng nhận kết nối mới, ngắt các máy trạm rồi chờ các luồng kết thúc. */
    @Override
    public void close() {
        if (!running) {
            return;
        }
        running = false;
        try {
            serverSocket.close();
        } catch (IOException e) {
            LOG.log(Level.FINE, "Lỗi khi đóng cổng máy chủ", e);
        }
        clients.forEach(client -> client.connection().close());
        workers.shutdown();
        try {
            if (!workers.awaitTermination(3, TimeUnit.SECONDS)) {
                workers.shutdownNow();
            }
        } catch (InterruptedException e) {
            workers.shutdownNow();
            Thread.currentThread().interrupt();
        }
        LOG.info("Máy chủ thông báo đã dừng");
    }

    /** Mỗi kết nối là một phiên riêng, kể cả khi cùng một người đăng nhập trên hai máy. */
    private static final class ClientSession {
        private final User user;
        private final PeerConnection connection;

        ClientSession(User user, PeerConnection connection) {
            this.user = user;
            this.connection = connection;
        }

        User user() {
            return user;
        }

        PeerConnection connection() {
            return connection;
        }
    }
}
