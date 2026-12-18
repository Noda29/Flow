package app.flow.learning.domain;

import java.util.Collection;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Predicate;

/**
 * Attendance counters of one student (in one course, or overall) and the percentage derived from them. Nothing of
 * this is stored: it is recomputed from {@link AttendanceRecord}s on every read (the table stays in 3NF).
 *
 * <p>Percentage = attended / countable × 100, rounded to a whole number, where "attended" and "countable" are decided
 * by each {@link AttendanceStatus} itself (present and late attend; an excused absence is not countable). When nothing
 * countable is marked yet the percentage is unknown ({@code null}), not 0 or 100: the UI shows "—".
 */
public final class AttendanceSummary {

    private final Map<AttendanceStatus, Integer> counts = new EnumMap<>(AttendanceStatus.class);
    private final int total;

    private AttendanceSummary(Collection<AttendanceStatus> statuses) {
        statuses.forEach(status -> counts.merge(status, 1, Integer::sum));
        this.total = statuses.size();
    }

    public static AttendanceSummary of(Collection<AttendanceStatus> statuses) {
        return new AttendanceSummary(statuses);
    }

    /** Number of marked lessons. */
    public int total() {
        return total;
    }

    public int count(AttendanceStatus status) {
        return counts.getOrDefault(status, 0);
    }

    /** Lessons the student was in the room for. */
    public int attended() {
        return sumWhere(AttendanceStatus::countsAsAttended);
    }

    /** Lessons that count towards the percentage (everything except excused absences). */
    public int countable() {
        return total - sumWhere(AttendanceStatus::isExcused);
    }

    /** Whole percent 0..100, or {@code null} when there is no countable lesson yet. */
    public Integer percent() {
        int countable = countable();
        return countable == 0 ? null : Math.round(attended() * 100f / countable);
    }

    private int sumWhere(Predicate<AttendanceStatus> rule) {
        return counts.entrySet().stream()
                .filter(entry -> rule.test(entry.getKey()))
                .mapToInt(Map.Entry::getValue)
                .sum();
    }

    @Override
    public String toString() {
        return "AttendanceSummary{" + counts + ", percent=" + percent() + "}";
    }
}
