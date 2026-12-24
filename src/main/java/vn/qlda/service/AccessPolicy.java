package vn.qlda.service;

import vn.qlda.exception.AccessDeniedException;
import vn.qlda.model.Project;
import vn.qlda.model.Role;
import vn.qlda.model.Task;
import vn.qlda.model.User;

/** Tập trung mọi quy tắc phân quyền vào một chỗ để dễ kiểm tra và không bỏ sót. */
public final class AccessPolicy {

    private AccessPolicy() {
    }

    public static boolean canCreateProject(User actor) {
        return actor.getRole() == Role.ADMIN || actor.getRole() == Role.MANAGER;
    }

    public static boolean canManage(User actor, Project project) {
        return actor.isAdmin()
                || (actor.getRole() == Role.MANAGER && actor.getId().equals(project.getManagerId()));
    }

    public static boolean canReportProgress(User actor, Project project, Task task) {
        return actor.getId().equals(task.getAssigneeId()) || canManage(actor, project);
    }

    static void requireAdmin(User actor) {
        if (!actor.isAdmin()) {
            throw new AccessDeniedException("Chức năng này chỉ dành cho quản trị viên.");
        }
    }

    static void requireManage(User actor, Project project) {
        if (!canManage(actor, project)) {
            throw new AccessDeniedException("Chỉ người quản lý dự án mới được thực hiện thao tác này.");
        }
    }

    /** Phạm vi dữ liệu: quản trị viên thấy tất cả (null), người khác chỉ thấy dự án của mình. */
    static Long visibilityOf(User actor) {
        return actor.isAdmin() ? null : actor.getId();
    }
}
