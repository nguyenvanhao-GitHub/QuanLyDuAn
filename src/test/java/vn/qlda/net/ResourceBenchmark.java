package vn.qlda.net;

import java.net.InetAddress;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import vn.qlda.TestEnv;
import vn.qlda.event.EventBus;
import vn.qlda.event.EventType;
import vn.qlda.model.Project;

/**
 * Chương trình đo tài nguyên (chạy riêng, không phải bài kiểm thử): lặp lại nhiều vòng kết nối, gửi tin, ngắt
 * kết nối rồi in số luồng và bộ nhớ, sau đó đo thời gian phát tin cho nhiều máy trạm.
 */
public final class ResourceBenchmark {

    private static final int WARM_UP = 20;
    private static final int ROUNDS = 4;
    private static final int CONNECTIONS_PER_ROUND = 250;
    private static final int CLIENTS = 20;
    private static final int MESSAGES_PER_CLIENT = 25;

    private final TestEnv env;
    private final NotificationServer server;
    private final Project project;
    private final String token;

    private ResourceBenchmark(TestEnv env, NotificationServer server) {
        this.env = env;
        this.server = server;
        this.project = env.project("DO1");
        this.token = env.login(env.member);
    }

    public static void main(String[] args) throws Exception {
        try (TestEnv env = new TestEnv(Files.createTempDirectory("qlda"));
             NotificationServer server = new NotificationServer(InetAddress.getLoopbackAddress(), 0, 50,
                     env.context.chatService())) {
            server.start();
            ResourceBenchmark benchmark = new ResourceBenchmark(env, server);
            benchmark.connectRepeatedly(WARM_UP);
            benchmark.printUsage(WARM_UP);
            for (int round = 1; round <= ROUNDS; round++) {
                benchmark.connectRepeatedly(CONNECTIONS_PER_ROUND);
                benchmark.printUsage(WARM_UP + round * CONNECTIONS_PER_ROUND);
            }
            benchmark.measureBroadcast();
        }
    }

    private NotificationClient connect(EventBus bus) throws InterruptedException {
        NotificationClient client = new NotificationClient("127.0.0.1", server.port(), env.member, token, bus,
                () -> { });
        client.start();
        while (!client.isOnline()) {
            Thread.sleep(1);
        }
        return client;
    }

    private void connectRepeatedly(int times) throws InterruptedException {
        for (int i = 0; i < times; i++) {
            EventBus bus = new EventBus();
            CountDownLatch received = new CountDownLatch(1);
            bus.subscribe(event -> {
                if (event.type() == EventType.CHAT) {
                    received.countDown();
                }
            });
            NotificationClient client = connect(bus);
            client.sendChat(project.getId(), "đo");
            received.await(5, TimeUnit.SECONDS);
            client.close();
        }
        while (server.clientCount() > 0) {
            Thread.sleep(5);
        }
        Thread.sleep(500);
    }

    private void printUsage(int connections) throws InterruptedException {
        for (int i = 0; i < 4; i++) {
            System.gc();
            Thread.sleep(100);
        }
        Runtime runtime = Runtime.getRuntime();
        System.out.printf("Sau %4d lượt kết nối: %d luồng, %d KB heap, %d kết nối CSDL đang bận%n", connections,
                Thread.getAllStackTraces().size(), (runtime.totalMemory() - runtime.freeMemory()) / 1024,
                env.context.database().poolStats().inUse());
    }

    private void measureBroadcast() throws InterruptedException {
        int deliveries = CLIENTS * CLIENTS * MESSAGES_PER_CLIENT;
        CountDownLatch received = new CountDownLatch(deliveries);
        List<NotificationClient> clients = new ArrayList<>();
        for (int i = 0; i < CLIENTS; i++) {
            EventBus bus = new EventBus();
            bus.subscribe(event -> {
                if (event.type() == EventType.CHAT) {
                    received.countDown();
                }
            });
            clients.add(connect(bus));
        }
        long start = System.nanoTime();
        for (NotificationClient client : clients) {
            new Thread(() -> {
                for (int i = 0; i < MESSAGES_PER_CLIENT; i++) {
                    client.sendChat(project.getId(), "tin " + i);
                }
            }).start();
        }
        boolean complete = received.await(60, TimeUnit.SECONDS);
        System.out.printf("%d máy trạm, mỗi máy gửi %d tin: %d lượt giao tin, %s, %d ms%n", CLIENTS,
                MESSAGES_PER_CLIENT, deliveries, complete ? "đủ" : "THIẾU",
                TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start));
        clients.forEach(NotificationClient::close);
    }
}
