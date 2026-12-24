package vn.qlda.view.panel;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.io.Serial;

import javax.swing.JComponent;
import javax.swing.JScrollPane;

import vn.qlda.controller.ProjectController;
import vn.qlda.controller.TaskController;
import vn.qlda.model.Project;
import vn.qlda.model.Task;
import vn.qlda.view.AppWindow;
import vn.qlda.view.Theme;
import vn.qlda.view.component.GanttChart;
import vn.qlda.view.component.Painting;
import vn.qlda.view.component.ProjectCombo;
import vn.qlda.view.dialog.TaskDialog;

/** Màn hình kế hoạch: biểu đồ Gantt và đường găng của một dự án. */
public final class PlanPanel extends BasePanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient TaskController tasks;
    private final transient ProjectController projects;
    private final ProjectCombo project = new ProjectCombo(null, this::reload);
    private final GanttChart chart = new GanttChart();

    public PlanPanel(AppWindow window, TaskController tasks, ProjectController projects) {
        super(window);
        this.tasks = tasks;
        this.projects = projects;
        add(toolbar(leftRow(project), rightRow(
                        new Swatch(Theme.PRIMARY), mutedLabel("Còn dư thời gian"),
                        new Swatch(Theme.DANGER), mutedLabel("Đường găng, trễ là trễ cả dự án"))),
                BorderLayout.NORTH);
        add(new JScrollPane(chart), BorderLayout.CENTER);
        chart.onOpen(this::edit);
    }

    @Override
    public String title() {
        return "Kế hoạch";
    }

    @Override
    public void refresh() {
        projects.loadProjects(loaded -> {
            project.setProjects(loaded);
            reload();
        }, window::showError);
    }

    private void reload() {
        Project chosen = project.selectedProject();
        if (chosen != null) {
            tasks.loadPlan(chosen.getId(),
                    plan -> chart.setData(chosen, plan.tasks(), plan.dependencies(), plan.critical()),
                    window::showError);
        }
    }

    private void edit(Task task) {
        if (!projects.canManage(project.selectedProject())) {
            return;
        }
        tasks.loadForm(task, data -> {
            new TaskDialog(window.frame(), tasks, task, data, window::showInfo).open();
            reload();
        }, window::showError);
    }

    /** Ô màu trong chú giải. */
    private static final class Swatch extends JComponent {
        @Serial
        private static final long serialVersionUID = 1L;
        private final Color color;

        Swatch(Color color) {
            this.color = color;
            setPreferredSize(new Dimension(22, 12));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = Painting.smooth(graphics);
            try {
                g.setColor(color);
                g.fillRoundRect(0, 0, getWidth(), getHeight(), 6, 6);
            } finally {
                g.dispose();
            }
        }
    }
}
