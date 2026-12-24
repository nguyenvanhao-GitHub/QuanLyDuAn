package vn.qlda.net;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.io.TempDir;

import vn.qlda.TestEnv;
import vn.qlda.event.AppEvent;
import vn.qlda.event.EventBus;
import vn.qlda.event.EventType;
import vn.qlda.model.Project;
import vn.qlda.model.User;

@Timeout(60)
class NotificationServerTest {

    private static final InetAddress LOCAL = InetAddress.getLoopbackAddress();

    @TempDir
    Path temp;
    private TestEnv env;
    private NotificationServer server;
    private final List<Peer> peers = new ArrayList<>();

    /** Một máy trạm giả lập với hộp thư nhận sự kiện từ mạng. */
    private final class Peer {
        final EventBus bus = new EventBus();
        final BlockingQueue<AppEvent> inbox = new LinkedBlockingQueue<>();
        final NotificationClient client;

        Peer(User user, String token) {
            bus.subscribe(event -> {
                if (event.remote() && event.type() != EventType.PRESENCE && event.type() != EventType.CONNECTION) {
                    inbox.add(event);
                }
            });
            client = new NotificationClient("127.0.0.1", server.port(), user, token, bus, () -> { });
            client.start();
            peers.add(this);
        }
    }

    @BeforeEach
    void setUp() throws IOException {
        env = new TestEnv(temp);
        server = new NotificationServer(LOCAL, 0, 30, env.context.chatService());
        server.start();
    }

    @AfterEach
    void tearDown() {
        peers.forEach(peer -> peer.client.close());
        server.close();
        env.close();
    }

    private Peer connect(User user) {
        Peer peer = new Peer(user, env.login(user));
        await(peer.client::isOnline);
        return peer;
    }

    private static void await(BooleanSupplier condition) {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        while (!condition.getAsBoolean()) {
            assertTrue(System.nanoTime() < deadline, "chờ quá lâu");
            Thread.onSpinWait();
        }
    }

    @Test
    @DisplayName("Mã phiên sai không vào được máy chủ")
    void rejectsInvalidToken() throws InterruptedException {
        Peer stranger = new Peer(env.member, "mã giả");
        Thread.sleep(300);
        assertFalse(stranger.client.isOnline());
        assertEquals(0, server.clientCount());
    }

    @Test
    @DisplayName("Tin nhắn tới thành viên dự án, không tới người ngoài, và được lưu lại")
    void deliversChatToMembersOnly() throws InterruptedException {
        Project project = env.project("DA1");
        Peer manager = connect(env.manager);
        Peer member = connect(env.member);
        Peer outsider = connect(env.outsider);

        assertTrue(member.client.sendChat(project.getId(), "Chào cả nhóm"));
        AppEvent received = manager.inbox.poll(3, TimeUnit.SECONDS);
        assertEquals("Chào cả nhóm", received.content());
        assertEquals(env.member.getFullName(), received.sender());
        assertNull(outsider.inbox.poll(300, TimeUnit.MILLISECONDS));
        assertEquals(1, env.context.chatService().history(env.manager, project.getId()).size());

        outsider.client.sendChat(project.getId(), "Chen vào");
        assertNull(manager.inbox.poll(300, TimeUnit.MILLISECONDS));
        assertTrue(outsider.client.isOnline(), "yêu cầu sai quyền không được làm rớt kết nối");
    }

    @Test
    @DisplayName("Sự kiện tại một máy được chuyển sang máy khác đúng người nhận")
    void forwardsEvents() throws InterruptedException {
        Project project = env.project("DA1");
        Peer manager = connect(env.manager);
        Peer member = connect(env.member);
        manager.bus.publish(AppEvent.dataChanged(project.getId(), "tên giả"));
        AppEvent changed = member.inbox.poll(3, TimeUnit.SECONDS);
        assertEquals(EventType.DATA_CHANGED, changed.type());
        assertEquals(env.manager.getFullName(), changed.sender());

        manager.bus.publish(AppEvent.notification(project.getId(), "", "Có việc mới", Set.of(env.member.getId())));
        assertEquals("Có việc mới", member.inbox.poll(3, TimeUnit.SECONDS).content());
        assertNull(manager.inbox.poll(200, TimeUnit.MILLISECONDS));
    }

    @Test
    @DisplayName("Dữ liệu rác chỉ làm hỏng kết nối gửi rác, máy khác vẫn hoạt động")
    void survivesGarbage() throws Exception {
        Project project = env.project("DA1");
        Peer manager = connect(env.manager);
        Peer member = connect(env.member);
        try (Socket bad = new Socket(LOCAL, server.port())) {
            new DataOutputStream(bad.getOutputStream()).writeInt(Integer.MAX_VALUE);
            bad.setSoTimeout(3_000);
            assertEquals(-1, bad.getInputStream().read(), "máy chủ phải đóng kết nối gửi rác");
        }
        member.client.sendChat(project.getId(), "Vẫn ổn");
        assertEquals("Vẫn ổn", manager.inbox.poll(3, TimeUnit.SECONDS).content());
    }

    @Test
    @DisplayName("20 kết nối cùng gửi 25 tin: mỗi máy nhận đủ 500 tin, không mất, không trùng")
    void handlesConcurrentClients() throws Exception {
        int clients = 20;
        int perClient = 25;
        Project project = env.project("DA1");
        String token = env.login(env.member);
        List<Peer> all = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            all.add(new Peer(env.member, token));
        }
        all.forEach(peer -> await(peer.client::isOnline));
        List<Thread> senders = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            int number = i;
            Thread sender = new Thread(() -> {
                for (int k = 0; k < perClient; k++) {
                    all.get(number).client.sendChat(project.getId(), number + ":" + k);
                }
            });
            senders.add(sender);
            sender.start();
        }
        for (Thread sender : senders) {
            sender.join();
        }
        for (Peer peer : all) {
            Set<String> distinct = new HashSet<>();
            for (int k = 0; k < clients * perClient; k++) {
                AppEvent event = peer.inbox.poll(20, TimeUnit.SECONDS);
                assertTrue(event != null, "thiếu tin nhắn");
                distinct.add(event.content());
            }
            assertEquals(clients * perClient, distinct.size());
            assertTrue(peer.inbox.isEmpty());
        }
    }

    @Test
    @DisplayName("Dừng máy chủ giải phóng cổng; máy trạm tự kết nối lại khi máy chủ mở lại")
    void releasesPortAndReconnects() throws Exception {
        Peer member = connect(env.member);
        int port = server.port();
        server.close();
        await(() -> !member.client.isOnline());
        assertThrows(IOException.class, () -> new Socket(LOCAL, port).close());
        server = new NotificationServer(LOCAL, port, 30, env.context.chatService());
        server.start();
        await(member.client::isOnline);
    }
}
