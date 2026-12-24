package vn.qlda.dao;

import java.util.Collection;
import java.util.List;

import vn.qlda.model.Project;
import vn.qlda.model.User;

/** Truy cập bảng {@code projects} và {@code project_members}. */
public interface ProjectDao extends CrudDao<Project> {

    /** Dự án mà người dùng quản lý hoặc tham gia. */
    List<Project> findVisibleTo(long userId);

    List<User> findMembers(long projectId);

    boolean isMember(long projectId, long userId);

    /** Thay toàn bộ danh sách thành viên. */
    void replaceMembers(long projectId, Collection<Long> userIds);
}
