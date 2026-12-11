package app.flow.assistant.domain;

import java.time.Instant;

/** A saved risk estimate together with what the student needs to recognise the task. */
public record StoredRisk(
        Long assignmentId, Long taskId, String title, Instant deadline, RiskScore score, Instant scoredAt) {}
