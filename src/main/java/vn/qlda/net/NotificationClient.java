package vn.qlda.net;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;

import vn.qlda.event.AppEvent;
import vn.qlda.event.EventBus;
import vn.qlda.event.EventType;
import vn.qlda.model.User;

/**
 * Máy trạm TCP. Chạy trên luồng riêng, tự kết nối lại với thời gian chờ tăng dần khi mất mạng.
 * Thông điệp nhận được đổi thành {@link AppEvent}; sự kiện phát sinh tại chỗ được chuyển lên máy chủ.
 */
public final class NotificationClient implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(NotificationClient.class.getName());
    private static final int CONNECT_TIMEOUT_MS = 3_000;
    private static final int READ_TIMEOUT_MS = 45_000;
    private static final int HEARTBEAT_SECONDS = 15;
    private static final long MAX_BACKOFF_MS = 30_000;

    private final String host;
    private final int port;
    private final User user;
    private final String token;
    private final EventBus events;
    private final Runnable beforeConnect;
    private final Runnable unsubscribe;
    private final Thread worker;
    private final ScheduledExecutorService heartbeat;

    private volatile PeerConnection connection;
    private volatile boolean running = true;
    private volatile boolean online;
    private volatile List<String> onlineUsers = List.of();

    /** @param beforeConnect việc cần làm trước mỗi lần kết nối (ví dụ: tự mở máy chủ nếu chưa có) */
    public NotificationClient(String host, int port, User user, String token, EventBus events,
                              Runnable beforeConnect) {
        this.host = host;
        this.port = port;
        this.user = user;
        this.token = token;
        this.events = events;
        this.beforeConnect = beforeConnect;
        this.unsubscribe = events.subscribe(this::forwardLocalEvent);
        this.worker = new Thread(this::connectLoop, "may-tram-nhan");
        this.worker.setDaemon(true);
        this.heartbeat = Executors.newSingleThreadScheduledExecutor(task -> {
            Thread thread = new Thread(task, "may-tram-nhip-tim");
            thread.setDaemon(true);
            return thread;
        });
    }

    public void start() {
        worker.start();
        heartbeat.scheduleAtFixedRate(() -> send(Message.of(MessageType.PING, "")),
                HEARTBEAT_SECONDS, HEARTBEAT_SECONDS, TimeUnit.SECONDS);
    }

    public boolean isOnline() {
        return online;
    }

    /** Tên những người đang trực tuyến theo lần thông báo gần nhất của máy chủ. */
    public List<String> onlineUsers() {
        return onlineUsers;
    }

    /** Gửi tin nhắn; trả về {@code false} nếu đang mất kết nối. */
    public boolean sendChat(long projectId, String text) {
        return send(Message.of(MessageType.CHAT, projectId, text, Set.of()));
    }

    private boolean send(Message message) {
        PeerConnection current = connection;
        return online && current != null && current.send(message);
    }

    private void forwardLocalEvent(AppEvent event) {
        if (event.remote()) {
            return; // vừa nhận từ máy chủ, không gửi ngược lại
        }
        if (event.type() == EventType.DATA_CHANGED) {
            send(Message.of(MessageType.DATA_CHANGED, event.projectId(), "", Set.of()));
        } else if (event.type() == EventType.NOTIFICATION
                && event.recipients().stream().anyMatch(id -> !id.equals(user.getId()))) {
            send(Message.of(MessageType.NOTIFICATION, event.projectId(), event.content(), event.recipients()));
        }
    }

    private void connectLoop() {
        long backoff = 1_000;
        while (running) {
            try {
                beforeConnect.run();
                if (connectAndRead()) {
                    backoff = 1_000; // đã từng kết nối được thì bắt đầu đếm lại
                } else {
                    return; // phiên bị từ chối, thử lại cũng vô ích
                }
            } catch (IOException | RuntimeException e) {
                LOG.log(Level.FINE, "Chưa kết nối được máy chủ thông báo", e);
            }
            setOnline(false);
            if (running) {
                backoff = pause(backoff);
            }
        }
    }

    private long pause(long backoff) {
        try {
            Thread.sleep(backoff);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            running = false;
        }
        return Math.min(backoff * 2, MAX_BACKOFF_MS);
    }

    private boolean connectAndRead() throws IOException {
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(host, port), CONNECT_TIMEOUT_MS);
            try (PeerConnection peer = new PeerConnection(socket, "may-tram")) {
                peer.setReadTimeout(READ_TIMEOUT_MS);
                peer.sendDirect(Message.of(MessageType.AUTH, token));
                if (peer.receive().type() != MessageType.AUTH_OK) {
                    LOG.warning("Máy chủ thông báo từ chối phiên làm việc");
                    setOnline(false);
                    return false;
                }
                peer.start();
                connection = peer;
                setOnline(true);
                while (running) {
                    dispatch(peer.receive());
                }
            } catch (IOException e) {
                if (!online) {
                    throw e;
                }
                LOG.log(Level.FINE, "Mất kết nối máy chủ thông báo", e);
            } finally {
                connection = null;
            }
        }
        return true;
    }

    private void dispatch(Message message) {
        EventType type = switch (message.type()) {
            case CHAT -> EventType.CHAT;
            case DATA_CHANGED -> EventType.DATA_CHANGED;
            case NOTIFICATION -> EventType.NOTIFICATION;
            case PRESENCE -> EventType.PRESENCE;
            case ERROR -> {
                LOG.warning(() -> "Máy chủ báo lỗi: " + message.text());
                yield null;
            }
            default -> null;
        };
        if (type == EventType.PRESENCE) {
            onlineUsers = message.text().lines().toList();
        }
        if (type != null) {
            LocalDateTime at = LocalDateTime.ofInstant(Instant.ofEpochMilli(message.timestamp()),
                    ZoneId.systemDefault());
            events.publish(new AppEvent(type, message.projectId(), message.sender(), message.text(),
                    message.recipients(), at, true));
        }
    }

    private void setOnline(boolean value) {
        if (online != value) {
            online = value;
            onlineUsers = List.of();
            events.publish(new AppEvent(EventType.CONNECTION, 0, "", value ? "online" : "offline",
                    Set.of(), LocalDateTime.now(), true));
        }
    }

    @Override
    public void close() {
        running = false;
        unsubscribe.run();
        heartbeat.shutdownNow();
        worker.interrupt();
        PeerConnection current = connection;
        if (current != null) {
            current.close();
        }
    }
}
