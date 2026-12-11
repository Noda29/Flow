package app.flow.tasks.domain.event;

import app.flow.shared.domain.DomainEvent;
import app.flow.tasks.domain.TaskStatus;
import java.time.Instant;

/** One student's assignment moved from one status to another. */
public record AssignmentStatusChanged(
        Long taskId, Long assignmentId, Long studentId, TaskStatus from, TaskStatus to, Instant occurredAt)
        implements DomainEvent {}
