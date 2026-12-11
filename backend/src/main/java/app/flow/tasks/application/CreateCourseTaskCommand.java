package app.flow.tasks.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * A teacher or group task within a course. {@code studentIds == null} means the whole group of the course;
 * {@code lessonId}, {@code maxScore} and {@code weight} are optional.
 */
public record CreateCourseTaskCommand(
        String title,
        String description,
        Long courseId,
        Long lessonId,
        Instant deadline,
        List<Long> studentIds,
        BigDecimal maxScore,
        BigDecimal weight) {}
