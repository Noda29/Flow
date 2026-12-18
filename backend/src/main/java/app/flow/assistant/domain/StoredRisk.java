package app.flow.assistant.domain;

import java.time.Duration;
import java.time.Instant;

/** A saved risk estimate together with what the student needs to recognise the task. */
public record StoredRisk(
        Long assignmentId, Long taskId, String title, Instant deadline, RiskScore score, Instant scoredAt) {

    /**
     * Whether the estimate should be recalculated before it is shown next to live reasons: it is older than
     * {@code maxAge}, or it was made before the deadline that has passed since (the reasons already say «Дедлайн уже
     * прошёл», the stored probability does not know it yet). Once recalculated, neither holds, so it never loops.
     */
    public boolean isOutdated(Instant now, Duration maxAge) {
        boolean tooOld = scoredAt.isBefore(now.minus(maxAge));
        boolean deadlinePassedSince = scoredAt.isBefore(deadline) && !deadline.isAfter(now);
        return tooOld || deadlinePassedSince;
    }
}
