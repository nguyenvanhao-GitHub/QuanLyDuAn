package vn.qlda.model;

/** Trạng thái của công việc, đi theo thứ tự: chưa bắt đầu, đang làm, chờ duyệt, hoàn thành. */
public enum TaskStatus {
    TODO("Chưa bắt đầu"),
    IN_PROGRESS("Đang làm"),
    REVIEW("Chờ duyệt"),
    DONE("Hoàn thành");

    private final String label;

    TaskStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    @Override
    public String toString() {
        return label;
    }
}
