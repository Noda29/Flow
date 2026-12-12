package app.flow.assistant.domain.event;

import app.flow.shared.domain.DomainEvent;
import java.time.Instant;

/** An assignment's risk rose to HIGH (published only on the change, not on every recalculation). */
public record RiskBecameHigh(Long assignmentId, Long studentId, double probability, Instant occurredAt)
        implements DomainEvent {}
