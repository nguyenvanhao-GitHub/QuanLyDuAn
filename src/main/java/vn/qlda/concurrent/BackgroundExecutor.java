package vn.qlda.concurrent;

import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

import javax.swing.SwingUtilities;

/**
 * Chạy việc nặng (CSDL, tệp) ở luồng nền rồi đưa kết quả về luồng giao diện (EDT). Swing không an toàn với
 * đa luồng nên mọi thao tác trên thành phần giao diện phải nằm trong EDT, còn mọi việc chậm phải nằm ngoài.
 */
public final class BackgroundExecutor implements AutoCloseable {

    private static final Logger LOG = Logger.getLogger(BackgroundExecutor.class.getName());
    private static final int THREADS = 4;

    private final ExecutorService executor;

    public BackgroundExecutor() {
        AtomicInteger number = new AtomicInteger();
        this.executor = Executors.newFixedThreadPool(THREADS, task -> {
            Thread thread = new Thread(task, "nen-" + number.incrementAndGet());
            thread.setDaemon(true);
            return thread;
        });
    }

    /**
     * @param work      việc chạy ở luồng nền
     * @param onSuccess nhận kết quả, chạy trên EDT
     * @param onError   nhận lỗi, chạy trên EDT
     */
    public <T> void submit(Callable<T> work, Consumer<T> onSuccess, Consumer<Exception> onError) {
        try {
            executor.execute(() -> {
                try {
                    T result = work.call();
                    SwingUtilities.invokeLater(() -> onSuccess.accept(result));
                } catch (Exception e) {
                    SwingUtilities.invokeLater(() -> onError.accept(e));
                }
            });
        } catch (RejectedExecutionException e) {
            LOG.log(Level.FINE, "Ứng dụng đang đóng, bỏ qua việc mới", e);
        }
    }

    /** Chờ các việc đang chạy hoàn tất trong thời gian ngắn rồi mới dừng hẳn. */
    @Override
    public void close() {
        executor.shutdown();
        try {
            if (!executor.awaitTermination(3, TimeUnit.SECONDS)) {
                executor.shutdownNow();
            }
        } catch (InterruptedException e) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        }
    }
}
