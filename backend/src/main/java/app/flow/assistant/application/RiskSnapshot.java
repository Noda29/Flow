package app.flow.assistant.application;

import app.flow.assistant.domain.StoredRisk;
import java.util.List;
import java.util.Map;

/**
 * Stored estimates and live reasons of one student, read in one read-only transaction so they describe the same
 * moment. {@code outdated}: an estimate is missing or stale, the caller should recalculate and read again.
 */
public record RiskSnapshot(List<StoredRisk> risks, Map<Long, List<String>> reasons, boolean outdated) {

    public RiskSnapshot {
        risks = List.copyOf(risks);
        reasons = Map.copyOf(reasons);
    }

    /** Reasons of one assignment; empty when there are none. */
    public List<String> reasonsOf(Long assignmentId) {
        return reasons.getOrDefault(assignmentId, List.of());
    }
}
