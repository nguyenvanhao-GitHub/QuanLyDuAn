package vn.qlda.concurrent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import vn.qlda.TestEnv;
import vn.qlda.event.AppEvent;
import vn.qlda.event.EventBus;
import vn.qlda.model.Project;

class DeadlineWatcherTest {

    @TempDir
    Path temp;

    @Test
    @DisplayName("Nhắc việc quá hạn và sắp đến hạn, mỗi việc chỉ một lần, không nhắc người khác")
    void remindsOnce() {
        try (TestEnv env = new TestEnv(temp)) {
            Project project = env.project("DA1");
            env.task(project, "Trễ", -5, -2);
            env.task(project, "Ngày mai", 0, 1);
            env.task(project, "Còn xa", 0, 9);
            EventBus bus = new EventBus();
            List<AppEvent> received = new CopyOnWriteArrayList<>();
            bus.subscribe(received::add);

            DeadlineWatcher watcher = new DeadlineWatcher(env.context.taskService(), bus, env.member);
            watcher.run();
            watcher.run();
            assertEquals(List.of("Công việc \"Trễ\" đã quá hạn 2 ngày", "Công việc \"Ngày mai\" đến hạn ngày mai"),
                    received.stream().map(AppEvent::content).toList());

            new DeadlineWatcher(env.context.taskService(), bus, env.manager).run();
            assertEquals(2, received.size());
        }
    }

    @Test
    @DisplayName("Tác vụ định kỳ ném ngoại lệ vẫn được chạy lại ở lượt sau")
    void schedulerSurvivesException() throws InterruptedException {
        AtomicInteger runs = new AtomicInteger();
        CountDownLatch threeRuns = new CountDownLatch(3);
        try (JobScheduler scheduler = new JobScheduler()) {
            scheduler.every("thử lỗi", 0, 10, TimeUnit.MILLISECONDS, () -> {
                runs.incrementAndGet();
                threeRuns.countDown();
                throw new IllegalStateException("cố ý");
            });
            assertTrue(threeRuns.await(5, TimeUnit.SECONDS), "chỉ chạy " + runs.get() + " lần");
        }
    }
}
