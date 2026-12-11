package app.flow.assistant.domain;

import java.time.Instant;

/** A task placed on a day; {@code fitsBeforeDeadline == false} means it lands on or after its due day. */
public record PlanEntry(
        Long assignmentId, Long taskId, String title, Instant deadline, RiskLevel risk, boolean fitsBeforeDeadline) {}
