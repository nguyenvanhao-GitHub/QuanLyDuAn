package vn.qlda.view.component;

/** Giá trị phần trăm, được bảng vẽ thành thanh tiến độ. */
public record Percent(int value) implements Comparable<Percent> {

    @Override
    public int compareTo(Percent other) {
        return Integer.compare(value, other.value);
    }
}
