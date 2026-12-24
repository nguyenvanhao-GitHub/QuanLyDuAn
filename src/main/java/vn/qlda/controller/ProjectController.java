package vn.qlda.controller;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;

import vn.qlda.concurrent.BackgroundExecutor;
import vn.qlda.model.Project;
import vn.qlda.model.User;
import vn.qlda.service.AccessPolicy;
import vn.qlda.service.ProjectService;
import vn.qlda.service.UserService;

/** Điều khiển các màn hình về dự án. */
public class ProjectController extends BaseController {

    /** Dữ liệu cần để mở hộp thoại dự án. */
    public record FormData(List<User> users, List<User> members) {
    }

    private final ProjectService projectService;
    private final UserService userService;

    public ProjectController(BackgroundExecutor background, User actor, ProjectService projectService,
                             UserService userService) {
        super(background, actor);
        this.projectService = projectService;
        this.userService = userService;
    }

    public boolean canCreate() {
        return AccessPolicy.canCreateProject(actor);
    }

    public boolean canManage(Project project) {
        return AccessPolicy.canManage(actor, project);
    }

    public void loadProjects(Consumer<List<Project>> onSuccess, Consumer<String> onError) {
        run(() -> projectService.findAll(actor), onSuccess, onError);
    }

    public void loadMembers(long projectId, Consumer<List<User>> onSuccess, Consumer<String> onError) {
        run(() -> projectService.findMembers(actor, projectId), onSuccess, onError);
    }

    public void loadForm(Project project, Consumer<FormData> onSuccess, Consumer<String> onError) {
        run(() -> new FormData(userService.findActive(),
                project.isNew() ? List.of() : projectService.findMembers(actor, project.getId())), onSuccess, onError);
    }

    public void save(Project project, Collection<Long> memberIds, Consumer<Project> onSuccess,
                     Consumer<String> onError) {
        run(() -> projectService.save(actor, project, memberIds), onSuccess, onError);
    }

    public void delete(Project project, Runnable onSuccess, Consumer<String> onError) {
        run(() -> {
            projectService.delete(actor, project.getId());
            return null;
        }, ignored -> onSuccess.run(), onError);
    }
}
