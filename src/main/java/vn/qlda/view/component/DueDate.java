package vn.qlda.view.component;

import java.time.LocalDate;

/** Hạn hoàn thành kèm cờ quá hạn, để bảng tô màu cảnh báo. */
public record DueDate(LocalDate date, boolean overdue) implements Comparable<DueDate> {

    @Override
    public int compareTo(DueDate other) {
        return date.compareTo(other.date);
    }
}
