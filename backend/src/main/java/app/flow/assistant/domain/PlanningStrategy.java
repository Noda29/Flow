package app.flow.assistant.domain;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/** Strategy: spreads open tasks over the coming days. */
public interface PlanningStrategy {

    PlanningMode mode();

    /**
     * @param today first day of the plan (local to {@code zone})
     * @param days length of the plan in days
     * @param perDay how many tasks fit into one day
     */
    StudyPlan plan(List<PlanCandidate> candidates, LocalDate today, int days, int perDay, ZoneId zone);
}
