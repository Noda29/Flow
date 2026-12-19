package app.flow.tasks.application;

import java.math.BigDecimal;
import java.util.List;

/**
 * The student's grade point average: {@code gpa} is {@code null} until at least one course has a final result.
 * {@code courses} lists every course of the group, those without a result too.
 */
public record GpaView(BigDecimal gpa, BigDecimal maxPoints, List<CourseGpaView> courses) {

    /** One course: its final percent and grade points, both {@code null} while nothing is graded. */
    public record CourseGpaView(Long courseId, String subjectName, BigDecimal finalPercent, BigDecimal points) {}
}
