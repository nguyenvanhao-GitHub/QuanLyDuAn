package vn.qlda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import vn.qlda.exception.ValidationException;
import vn.qlda.model.Task;

class ScheduleCalculatorTest {

    private static final LocalDate DAY = LocalDate.of(2026, 1, 1);

    private static Task task(long id, int from, int to) {
        Task task = new Task();
        task.setId(id);
        task.setTitle("T" + id);
        task.setStartDate(DAY.plusDays(from));
        task.setDueDate(DAY.plusDays(to));
        return task;
    }

    @Test
    @DisplayName("Sắp xếp tô-pô đặt công việc trước lên trước")
    void ordersPredecessorsFirst() {
        List<Long> order = ScheduleCalculator.topologicalOrder(List.of(3L, 2L, 1L),
                Map.of(3L, Set.of(2L), 2L, Set.of(1L)));
        assertEquals(List.of(1L, 2L, 3L), order);
    }

    @Test
    @DisplayName("Phát hiện vòng phụ thuộc")
    void detectsCycle() {
        assertThrows(ValidationException.class, () -> ScheduleCalculator.topologicalOrder(List.of(1L, 2L, 3L),
                Map.of(1L, Set.of(3L), 2L, Set.of(1L), 3L, Set.of(2L))));
        assertThrows(ValidationException.class,
                () -> ScheduleCalculator.topologicalOrder(List.of(1L), Map.of(1L, Set.of(1L))));
    }

    @Test
    @DisplayName("Đường găng gồm chuỗi dài nhất, bỏ qua nhánh còn dư thời gian")
    void findsCriticalPath() {
        // 1 (ngày 0-4) -> 2 (5-9) -> 4 (10-12); 1 -> 3 (5-6) -> 4: nhánh 3 dư 3 ngày
        List<Task> tasks = List.of(task(1, 0, 4), task(2, 5, 9), task(3, 5, 6), task(4, 10, 12));
        Map<Long, Set<Long>> before = Map.of(2L, Set.of(1L), 3L, Set.of(1L), 4L, Set.of(2L, 3L));
        assertEquals(Set.of(1L, 2L, 4L), ScheduleCalculator.criticalPath(tasks, before));
        assertTrue(ScheduleCalculator.criticalPath(List.of(), Map.of()).isEmpty());
    }

    @Test
    @DisplayName("Dời dây chuyền các công việc phía sau, giữ nguyên số ngày")
    void shiftsSuccessors() {
        Task first = task(1, 0, 7);
        Task second = task(2, 5, 9);
        Task third = task(3, 10, 11);
        List<Task> moved = ScheduleCalculator.shiftSuccessors(List.of(third, second, first),
                Map.of(2L, Set.of(1L), 3L, Set.of(2L)));
        assertEquals(List.of(second, third), moved);
        assertEquals(DAY.plusDays(8), second.getStartDate());
        assertEquals(DAY.plusDays(12), second.getDueDate());
        assertEquals(DAY.plusDays(13), third.getStartDate());
        assertEquals(2, third.getDurationDays());
    }
}
