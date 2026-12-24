package vn.qlda.concurrent;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.logging.Level;
import java.util.logging.Logger;

/** Chạy định kỳ các tác vụ nền: sao lưu tự động, nhắc hạn công việc. */
public final class JobScheduler implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(JobScheduler.class.getName());

    private final ScheduledExecutorService executor;

    public JobScheduler() {
        AtomicInteger number = new AtomicInteger();
        this.executor = Executors.newScheduledThreadPool(2, task -> {
            Thread thread = new Thread(task, "dinh-ky-" + number.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * Lặp lại {@code job}. Ngoại lệ phải được giữ lại ở đây, nếu để thoát ra ngoài thì
     * {@link ScheduledExecutorService} sẽ âm thầm hủy mọi lần chạy sau.
     */
    public ScheduledFuture<?> every(String name, long initialDelay, long period, TimeUnit unit, Runnable job) {
        return executor.scheduleWithFixedDelay(() -> {
            try {
                job.run();
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Tác vụ định kỳ \"" + name + "\" bị lỗi", e);
            }
        }, initialDelay, period, unit);
    }

    @Override
    public void close() {
        executor.shutdownNow();
    }
}
