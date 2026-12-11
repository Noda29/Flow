package app.flow.tasks.domain;

import app.flow.tasks.domain.grading.GradedWork;
import app.flow.tasks.domain.grading.GradingStrategy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Final results of a course: collects each student's scored works from the course tasks and hands them to the
 * course's {@link GradingStrategy}. Works without a score do not count (see the strategy contract).
 */
public class CourseGradebook {

    private final GradingStrategy strategy;

    public CourseGradebook(GradingStrategy strategy) {
        this.strategy = Objects.requireNonNull(strategy, "strategy must not be null");
    }

    /** One result per student, in the given order; students without scored works get {@code finalPercent = null}. */
    public List<StudentGrade> grades(Collection<Task> courseTasks, Collection<Long> studentIds) {
        Map<Long, List<GradedWork>> works = new HashMap<>();
        for (Task task : courseTasks) {
            for (TaskAssignment assignment : task.getAssignments()) {
                assignment
                        .gradedWork()
                        .ifPresent(work -> works.computeIfAbsent(assignment.getStudentId(), id -> new ArrayList<>())
                                .add(work));
            }
        }
        return studentIds.stream()
                .map(id -> {
                    List<GradedWork> own = works.getOrDefault(id, List.of());
                    return new StudentGrade(
                            id, own.size(), strategy.finalPercent(own).orElse(null));
                })
                .toList();
    }
}
