package app.flow.assistant.domain;

import java.util.Comparator;

/** Nearest deadline first; on equal deadlines the riskier task first. */
public class EarliestDeadlinePlanning extends OrderedPlanningStrategy {

    @Override
    public PlanningMode mode() {
        return PlanningMode.EARLIEST_DEADLINE;
    }

    @Override
    protected Comparator<PlanCandidate> order() {
        return Comparator.comparing(PlanCandidate::deadline)
                .thenComparing(c -> c.risk().probability(), Comparator.reverseOrder())
                .thenComparing(PlanCandidate::assignmentId);
    }
}
