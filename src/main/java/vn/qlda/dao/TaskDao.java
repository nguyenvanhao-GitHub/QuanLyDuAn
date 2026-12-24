package vn.qlda.dao;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;

/** Truy cập bảng {@code tasks} và {@code task_dependencies}. */
public interface TaskDao extends CrudDao<Task> {

    /** Tìm theo điều kiện lọc; chỉ trả về công việc thuộc dự án mà {@code visibleToUserId} tham gia (null: tất cả). */
    List<Task> search(TaskFilter filter, Long visibleToUserId);

    /** Khóa: mã công việc; giá trị: tập mã công việc phải xong trước. */
    Map<Long, Set<Long>> findDependencies(long projectId);

    void replaceDependencies(long taskId, Collection<Long> predecessorIds);

    int countOpenAssigned(long projectId, long userId);
}
