package vn.qlda.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import vn.qlda.TestEnv;
import vn.qlda.event.AppEvent;
import vn.qlda.event.EventType;
import vn.qlda.exception.AccessDeniedException;
import vn.qlda.exception.ConcurrentUpdateException;
import vn.qlda.exception.ValidationException;
import vn.qlda.model.Project;
import vn.qlda.model.ProjectStatus;
import vn.qlda.model.Task;
import vn.qlda.model.TaskFilter;
import vn.qlda.model.TaskStatus;
import vn.qlda.model.report.ProjectReport;

class ProjectAndTaskServiceTest {

    @TempDir
    Path temp;
    private TestEnv env;
    private ProjectService projects;
    private TaskService tasks;

    @BeforeEach
    void setUp() {
        env = new TestEnv(temp);
        projects = env.context.projectService();
        tasks = env.context.taskService();
    }

    @AfterEach
    void tearDown() {
        env.close();
    }

    @Test
    @DisplayName("Mỗi người chỉ thấy dự án mình tham gia")
    void limitsVisibility() {
        Project project = env.project("DA1");
        assertEquals(1, projects.findAll(env.admin).size());
        assertEquals(1, projects.findAll(env.member).size());
        assertTrue(projects.findAll(env.outsider).isEmpty());
        assertThrows(AccessDeniedException.class, () -> projects.getVisible(env.outsider, project.getId()));
        env.task(project, "Việc riêng", 0, 1);
        assertTrue(tasks.search(env.outsider, TaskFilter.all()).isEmpty());
    }

    @Test
    @DisplayName("Thành viên không được tạo dự án hay sửa công việc")
    void deniesMemberWrites() {
        Project project = env.project("DA1");
        assertThrows(AccessDeniedException.class, () -> projects.delete(env.member, project.getId()));
        assertThrows(AccessDeniedException.class,
                () -> tasks.save(env.member, env.newTask(project, "X", 0, 1), List.of(), false));
    }

    @Test
    @DisplayName("Mã dự án trùng và ngày sai bị từ chối, giao dịch được hủy trọn vẹn")
    void validatesProject() {
        env.project("DA1");
        assertThrows(ValidationException.class, () -> env.project("da1"));
        assertEquals(1, projects.findAll(env.admin).size());
        Project project = projects.findAll(env.admin).get(0);
        project.setEndDate(project.getStartDate().minusDays(1));
        assertThrows(ValidationException.class, () -> projects.save(env.manager, project, Set.of()));
    }

    @Test
    @DisplayName("Không bỏ được thành viên còn việc dở, không thu hẹp dự án làm hở công việc")
    void protectsRunningWork() {
        Project project = env.project("DA1");
        env.task(project, "Đang làm", 0, 15);
        assertThrows(ValidationException.class, () -> projects.save(env.manager, project, Set.of()));
        project.setEndDate(env.today.plusDays(5));
        assertThrows(ValidationException.class,
                () -> projects.save(env.manager, project, Set.of(env.member.getId())));
    }

    @Test
    @DisplayName("Công việc phải nằm trong thời gian dự án và giao cho thành viên dự án")
    void validatesTask() {
        Project project = env.project("DA1");
        assertThrows(ValidationException.class, () -> env.task(project, "Quá xa", 0, 21));
        Task task = env.newTask(project, "Sai người", 0, 1);
        task.setAssigneeId(env.outsider.getId());
        assertThrows(ValidationException.class, () -> tasks.save(env.manager, task, List.of(), false));
    }

    @Test
    @DisplayName("Không cho tạo vòng phụ thuộc giữa các công việc")
    void rejectsDependencyCycle() {
        Project project = env.project("DA1");
        Task first = env.task(project, "A", 0, 1);
        Task second = env.task(project, "B", 2, 3, first);
        assertThrows(ValidationException.class,
                () -> tasks.save(env.manager, first, List.of(second.getId()), true));
        assertTrue(tasks.findDependencies(env.manager, project.getId()).get(first.getId()) == null);
    }

    @Test
    @DisplayName("Lùi hạn công việc trước: từ chối, hoặc tự dời công việc sau khi được chọn")
    void cascadesSchedule() {
        Project project = env.project("DA1");
        Task first = env.task(project, "A", 0, 2);
        Task second = env.task(project, "B", 3, 5, first);
        first.setDueDate(env.today.plusDays(6));
        assertThrows(ValidationException.class, () -> tasks.save(env.manager, first, List.of(), false));

        Task fresh = find(first);
        fresh.setDueDate(env.today.plusDays(6));
        assertEquals(1, tasks.save(env.manager, fresh, List.of(), true));
        assertEquals(env.today.plusDays(7), find(second).getStartDate());
        assertEquals(env.today.plusDays(9), find(second).getDueDate());
    }

    @Test
    @DisplayName("Bị từ chối rồi sửa và lưu lại trên cùng đối tượng thì vẫn được")
    void retriesAfterRejection() {
        Project project = env.project("DA1");
        Task first = env.task(project, "A", 0, 2);
        env.task(project, "B", 3, 5, first);
        first.setDueDate(env.today.plusDays(6));
        assertThrows(ValidationException.class, () -> tasks.save(env.manager, first, List.of(), false));
        assertEquals(1, tasks.save(env.manager, first, List.of(), true));

        Task fresh = env.newTask(project, "C", 0, 1);
        assertThrows(ValidationException.class,
                () -> tasks.save(env.manager, fresh, List.of(first.getId()), false));
        assertTrue(fresh.isNew());
        tasks.save(env.manager, fresh, List.of(), false);
        assertEquals(3, tasks.search(env.manager, TaskFilter.ofProject(project.getId())).size());
    }

    @Test
    @DisplayName("Thành viên báo 100% thì chờ duyệt, quản lý duyệt mới hoàn thành")
    void followsReviewFlow() {
        Project project = env.project("DA1");
        Task task = env.task(project, "A", 0, 2);
        List<AppEvent> events = new ArrayList<>();
        env.context.events().subscribe(events::add);

        assertEquals(TaskStatus.IN_PROGRESS,
                tasks.reportProgress(env.member, task.getId(), 40, "Xong phần đầu").getStatus());
        assertEquals(TaskStatus.REVIEW, tasks.reportProgress(env.member, task.getId(), 100, null).getStatus());
        AppEvent last = events.get(events.size() - 1);
        assertEquals(EventType.NOTIFICATION, last.type());
        assertEquals(Set.of(env.manager.getId()), last.recipients());

        assertEquals(TaskStatus.DONE, tasks.reportProgress(env.manager, task.getId(), 100, "Đạt").getStatus());
        assertThrows(ValidationException.class, () -> tasks.reportProgress(env.member, task.getId(), 50, null));
        assertEquals(3, tasks.findHistory(env.member, task.getId()).size());
    }

    @Test
    @DisplayName("Chưa xong công việc tiền nhiệm, hoặc dự án tạm dừng, thì không báo được tiến độ")
    void waitsForPredecessor() {
        Project project = env.project("DA1");
        Task first = env.task(project, "A", 0, 1);
        Task second = env.task(project, "B", 2, 3, first);
        assertThrows(ValidationException.class, () -> tasks.reportProgress(env.member, second.getId(), 10, null));
        tasks.reportProgress(env.manager, first.getId(), 100, null);
        assertEquals(10, tasks.reportProgress(env.member, second.getId(), 10, null).getProgress());

        project.setStatus(ProjectStatus.ON_HOLD);
        projects.save(env.manager, project, Set.of(env.member.getId()));
        assertThrows(ValidationException.class, () -> tasks.reportProgress(env.member, second.getId(), 20, null));
    }

    @Test
    @DisplayName("Khóa lạc quan: người lưu sau trên bản cũ bị từ chối")
    void detectsConcurrentUpdate() {
        Project project = env.project("DA1");
        Task task = env.task(project, "A", 0, 2);
        Task copyA = find(task);
        Task copyB = find(task);
        copyA.setTitle("Sửa bởi máy A");
        tasks.save(env.manager, copyA, List.of(), false);
        copyB.setTitle("Sửa bởi máy B");
        assertThrows(ConcurrentUpdateException.class, () -> tasks.save(env.manager, copyB, List.of(), false));
        assertEquals("Sửa bởi máy A", find(task).getTitle());
    }

    @Test
    @DisplayName("Tìm kiếm tiếng Việt có dấu; ký tự % được hiểu là ký tự thường")
    void searchesLiterally() {
        Project project = env.project("DA1");
        env.task(project, "Thiết kế giao diện", 0, 1);
        env.task(project, "Đạt 100% kiểm thử", 0, 1);
        assertEquals(1, searchTitle("thiết kế").size());
        assertEquals(1, searchTitle("0% k").size());
        assertEquals(1, searchTitle("%").size());
        assertEquals(0, searchTitle("' OR 1=1 --").size());
    }

    private List<Task> searchTitle(String keyword) {
        return tasks.search(env.manager, new TaskFilter(null, null, null, keyword, false));
    }

    @Test
    @DisplayName("Báo cáo: tiến độ trung bình có trọng số theo số ngày và đếm đúng việc quá hạn")
    void buildsReport() {
        Project project = env.project("DA1");
        Task longTask = env.task(project, "Dài 9 ngày", -9, -1);
        env.task(project, "Ngắn 1 ngày", 5, 5);
        tasks.reportProgress(env.member, longTask.getId(), 50, null);
        ProjectReport report = env.context.reportService().projectReport(env.member, project.getId());
        assertEquals(45, report.actualProgress(), 0.01);
        assertEquals(90, report.plannedProgress(), 0.01);
        assertEquals(1, report.overdueCount());
        assertEquals(ProjectReport.Health.LATE, report.health());
        assertEquals(1, report.members().size());
    }

    private Task find(Task task) {
        return tasks.search(env.manager, TaskFilter.ofProject(task.getProjectId())).stream()
                .filter(task::equals).findFirst().orElseThrow();
    }
}
