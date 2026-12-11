package app.flow.assistant.domain;

import java.util.Comparator;

/** Highest risk of missing first (what the model or the rules worry about most); then the nearer deadline. */
public class HighestRiskPlanning extends OrderedPlanningStrategy {

    @Override
    public PlanningMode mode() {
        return PlanningMode.HIGHEST_RISK;
    }

    @Override
    protected Comparator<PlanCandidate> order() {
        return Comparator.comparing((PlanCandidate c) -> c.risk().probability(), Comparator.reverseOrder())
                .thenComparing(PlanCandidate::deadline)
                .thenComparing(PlanCandidate::assignmentId);
    }
}
