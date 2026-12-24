package vn.qlda.model;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

/**
 * Lớp cha trừu tượng của mọi thực thể có khóa chính trong CSDL.
 * Tập trung trường {@code id}, quy tắc so sánh bằng nhau và khả năng tuần tự hóa
 * để các lớp con không phải lặp lại.
 */
public abstract class BaseEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    protected BaseEntity() {
    }

    protected BaseEntity(Long id) {
        this.id = id;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    /** Thực thể chưa được lưu thì chưa có khóa chính. */
    public boolean isNew() {
        return id == null;
    }

    @Override
    public final boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (other == null || getClass() != other.getClass()) {
            return false;
        }
        return id != null && id.equals(((BaseEntity) other).id);
    }

    @Override
    public final int hashCode() {
        return Objects.hash(getClass().getName(), id);
    }
}
