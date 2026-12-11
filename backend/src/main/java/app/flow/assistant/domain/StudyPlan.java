package app.flow.assistant.domain;

import java.util.List;

/** Days of the plan in order (empty days included) and what did not fit into the horizon. */
public record StudyPlan(PlanningMode mode, List<PlannedDay> days, List<PlanEntry> unplanned) {

    public StudyPlan {
        days = List.copyOf(days);
        unplanned = List.copyOf(unplanned);
    }
}
