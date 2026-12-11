package app.flow.assistant.domain;

import java.time.Instant;

/** An open assignment that can be put into a plan, with its current risk estimate. */
public record PlanCandidate(Long assignmentId, Long taskId, String title, Instant deadline, RiskScore risk) {}
