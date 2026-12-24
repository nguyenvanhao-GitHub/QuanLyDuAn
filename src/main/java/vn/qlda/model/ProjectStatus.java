package vn.qlda.model;

/** Trạng thái của dự án. */
public enum ProjectStatus {
    PLANNING("Lập kế hoạch"),
    ACTIVE("Đang thực hiện"),
    ON_HOLD("Tạm dừng"),
    COMPLETED("Hoàn thành");

    private final String label;

    ProjectStatus(String label) {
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
