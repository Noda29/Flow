package app.flow.assistant.application;

import app.flow.assistant.domain.StudyPlan;
import java.util.List;
import java.util.Map;

/** A study plan plus the risk reasons of its assignments (by assignment id), so plan cards can show them too. */
public record ExplainedPlan(StudyPlan plan, Map<Long, List<String>> reasons) {

    public ExplainedPlan {
        if (plan == null) {
            throw new IllegalArgumentException("plan is required");
        }
        reasons = reasons == null ? Map.of() : Map.copyOf(reasons);
    }

    /** Reasons of one assignment; empty when there are none. */
    public List<String> reasonsOf(Long assignmentId) {
        return reasons.getOrDefault(assignmentId, List.of());
    }
}
