package app.flow.analytics.domain;

import java.math.BigDecimal;

/**
 * The student's progress in one course of their group next to the group average. Percentages are of the maximum
 * score of scored work; {@code null} while nothing is scored.
 */
public record CourseProgress(
        Long courseId,
        String subjectName,
        int total,
        int done,
        BigDecimal myScorePercent,
        BigDecimal groupScorePercent) {}
