package app.flow.tasks.domain.event;

import app.flow.shared.domain.DomainEvent;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * The author scored (or re-scored) a student's accepted work. Published only when the score actually changed.
 * {@code maxScore} is null for a task without a maximum.
 */
public record AssignmentGraded(
        Long taskId,
        Long assignmentId,
        Long studentId,
        Long graderId,
        BigDecimal score,
        BigDecimal maxScore,
        Instant occurredAt)
        implements DomainEvent {}
