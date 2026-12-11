package app.flow.tasks.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * Everything needed to create any kind of task. Fields a kind does not use ({@code lessonId} outside teacher tasks;
 * {@code studentIds}, {@code maxScore}, {@code weight} for a personal task) must be {@code null}; the factory rejects
 * them instead of dropping them.
 */
public record TaskDraft(
        String title,
        String description,
        Long authorId,
        Long courseOfferingId,
        Long lessonId,
        Instant deadline,
        List<Long> studentIds,
        BigDecimal maxScore,
        BigDecimal weight,
        Instant createdAt) {}
