package vn.qlda.service;

import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import vn.qlda.exception.ValidationException;
import vn.qlda.model.Task;

/**
 * Các phép tính trên mạng công việc (đồ thị có hướng, cạnh đi từ công việc trước tới công việc sau).
 * Lớp chỉ gồm hàm thuần túy, không đụng tới CSDL nên kiểm thử được độc lập.
 */
public final class ScheduleCalculator {

    private ScheduleCalculator() {
    }

    /**
     * Sắp xếp tô-pô bằng thuật toán Kahn, độ phức tạp O(V + E).
     *
     * @throws ValidationException nếu quan hệ phụ thuộc tạo thành vòng tròn
     */
    public static List<Long> topologicalOrder(Collection<Long> taskIds, Map<Long, Set<Long>> predecessors) {
        Map<Long, Integer> waiting = new HashMap<>();
        Map<Long, List<Long>> successors = new HashMap<>();
        for (Long id : taskIds) {
            Set<Long> before = predecessors.getOrDefault(id, Set.of());
            waiting.put(id, before.size());
            before.forEach(p -> successors.computeIfAbsent(p, key -> new ArrayList<>()).add(id));
        }
        Deque<Long> ready = new ArrayDeque<>();
        taskIds.stream().filter(id -> waiting.get(id) == 0).forEach(ready::add);

        List<Long> order = new ArrayList<>();
        while (!ready.isEmpty()) {
            Long id = ready.poll();
            order.add(id);
            for (Long next : successors.getOrDefault(id, List.of())) {
                if (waiting.merge(next, -1, Integer::sum) == 0) {
                    ready.add(next);
                }
            }
        }
        if (order.size() < taskIds.size()) {
            throw new ValidationException("Quan hệ phụ thuộc giữa các công việc tạo thành vòng tròn.");
        }
        return order;
    }

    /**
     * Tìm đường găng (critical path): những công việc mà chỉ cần trễ một ngày là cả dự án trễ theo.
     *
     * <p>Lịch được lấy đúng theo ngày đã lập. Độ trễ cho phép của một công việc là số ngày có thể lùi mà
     * không đẩy lùi ngày kết thúc của dự án; công việc có độ trễ cho phép bằng 0 nằm trên đường găng.</p>
     */
    public static Set<Long> criticalPath(Collection<Task> tasks, Map<Long, Set<Long>> predecessors) {
        if (tasks.isEmpty()) {
            return Set.of();
        }
        Map<Long, Task> byId = index(tasks);
        List<Long> order = topologicalOrder(byId.keySet(), predecessors);
        LocalDate projectEnd = tasks.stream().map(Task::getDueDate).max(LocalDate::compareTo).orElseThrow();

        // Đi ngược từ cuối: ngày kết thúc muộn nhất = ngày trước khi công việc sau bắt đầu muộn nhất
        Map<Long, LocalDate> latestFinish = new HashMap<>();
        byId.keySet().forEach(id -> latestFinish.put(id, projectEnd));
        Set<Long> critical = new HashSet<>();
        for (int i = order.size() - 1; i >= 0; i--) {
            Task task = byId.get(order.get(i));
            LocalDate finish = latestFinish.get(task.getId());
            LocalDate limitForPredecessors = finish.minusDays(task.getDurationDays());
            for (Long before : predecessors.getOrDefault(task.getId(), Set.of())) {
                latestFinish.merge(before, limitForPredecessors, (a, b) -> a.isBefore(b) ? a : b);
            }
            if (!finish.isAfter(task.getDueDate())) {
                critical.add(task.getId());
            }
        }
        return critical;
    }

    /**
     * Dời các công việc phía sau khi công việc trước kết thúc muộn hơn, giữ nguyên số ngày thực hiện.
     * Sửa trực tiếp ngày trong {@code tasks} và trả về những công việc đã bị dời.
     */
    public static List<Task> shiftSuccessors(Collection<Task> tasks, Map<Long, Set<Long>> predecessors) {
        Map<Long, Task> byId = index(tasks);
        List<Task> moved = new ArrayList<>();
        for (Long id : topologicalOrder(byId.keySet(), predecessors)) {
            Task task = byId.get(id);
            LocalDate earliest = predecessors.getOrDefault(id, Set.of()).stream()
                    .map(p -> byId.get(p).getDueDate().plusDays(1))
                    .max(LocalDate::compareTo)
                    .orElse(task.getStartDate());
            if (task.getStartDate().isBefore(earliest)) {
                long duration = task.getDurationDays();
                task.setStartDate(earliest);
                task.setDueDate(earliest.plusDays(duration - 1));
                moved.add(task);
            }
        }
        return moved;
    }

    private static Map<Long, Task> index(Collection<Task> tasks) {
        Map<Long, Task> byId = new HashMap<>();
        tasks.forEach(task -> byId.put(task.getId(), task));
        return byId;
    }
}
