package app.flow.assistant.domain;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Template Method for planning: tasks are taken in the strategy's order and each goes to the first day that still
 * has room. Only the order differs between strategies.
 */
public abstract class OrderedPlanningStrategy implements PlanningStrategy {

    static final int MAX_DAYS = 31;
    static final int MAX_PER_DAY = 10;

    /** The order in which tasks claim free slots. */
    protected abstract Comparator<PlanCandidate> order();

    @Override
    public final StudyPlan plan(List<PlanCandidate> candidates, LocalDate today, int days, int perDay, ZoneId zone) {
        if (days < 1 || days > MAX_DAYS) {
            throw new IllegalArgumentException("days must be between 1 and " + MAX_DAYS);
        }
        if (perDay < 1 || perDay > MAX_PER_DAY) {
            throw new IllegalArgumentException("perDay must be between 1 and " + MAX_PER_DAY);
        }
        List<List<PlanEntry>> slots = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            slots.add(new ArrayList<>());
        }
        List<PlanEntry> unplanned = new ArrayList<>();

        for (PlanCandidate c : candidates.stream().sorted(order()).toList()) {
            LocalDate due = c.deadline().atZone(zone).toLocalDate();
            int day = firstFreeDay(slots, perDay);
            if (day < 0) {
                unplanned.add(entry(c, false));
            } else {
                // Working on the due day itself is already cutting it close.
                slots.get(day).add(entry(c, today.plusDays(day).isBefore(due)));
            }
        }

        List<PlannedDay> plannedDays = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            plannedDays.add(new PlannedDay(today.plusDays(i), slots.get(i)));
        }
        return new StudyPlan(mode(), plannedDays, unplanned);
    }

    private static int firstFreeDay(List<List<PlanEntry>> slots, int perDay) {
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i).size() < perDay) {
                return i;
            }
        }
        return -1;
    }

    private static PlanEntry entry(PlanCandidate c, boolean fits) {
        return new PlanEntry(
                c.assignmentId(), c.taskId(), c.title(), c.deadline(), c.risk().level(), fits);
    }
}
