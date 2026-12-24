package vn.qlda.concurrent;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import vn.qlda.event.AppEvent;
import vn.qlda.event.EventBus;
import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;
import vn.qlda.model.TaskStatus;
import vn.qlda.model.User;
import vn.qlda.service.TaskService;

/** Tác vụ định kỳ nhắc người dùng về công việc của mình đã quá hạn hoặc đến hạn trong ngày mai. */
public final class DeadlineWatcher implements Runnable {

    private final TaskService taskService;
    private final EventBus events;
    private final User user;
    /** Mỗi công việc chỉ nhắc một lần cho mỗi hạn, tránh làm phiền. */
    private final Set<String> reminded = ConcurrentHashMap.newKeySet();

    public DeadlineWatcher(TaskService taskService, EventBus events, User user) {
        this.taskService = taskService;
        this.events = events;
        this.user = user;
    }

    @Override
    public void run() {
        LocalDate today = LocalDate.now();
        List<Task> mine = taskService.search(user, new TaskFilter(null, user.getId(), null, null, false));
        for (Task task : mine) {
            boolean waitingForMe = task.getStatus() == TaskStatus.TODO || task.getStatus() == TaskStatus.IN_PROGRESS;
            if (!waitingForMe || task.getDueDate().isAfter(today.plusDays(1))) {
                continue;
            }
            if (reminded.add(task.getId() + "@" + task.getDueDate())) {
                events.publish(AppEvent.notification(task.getProjectId(), "Nhắc hạn", describe(task, today),
                        Set.of(user.getId())));
            }
        }
    }

    private static String describe(Task task, LocalDate today) {
        String when;
        if (task.getDueDate().isBefore(today)) {
            when = "đã quá hạn " + (today.toEpochDay() - task.getDueDate().toEpochDay()) + " ngày";
        } else {
            when = task.getDueDate().equals(today) ? "đến hạn hôm nay" : "đến hạn ngày mai";
        }
        return "Công việc \"" + task.getTitle() + "\" " + when;
    }
}
