package app.flow.learning.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;

/**
 * How much of the timetable to show around a date. Each constant computes its own range, so callers never switch on
 * the period. Boundaries are local midnights in the college zone, converted to instants: a lesson at 05:30 Bishkek
 * time belongs to that local day even though it is still the previous day in UTC.
 */
public enum SchedulePeriod {
    DAY {
        @Override
        public TimeRange around(LocalDate date, ZoneId zone) {
            return between(date, date.plusDays(1), zone);
        }
    },
    /** Monday to Sunday of the week containing the date. */
    WEEK {
        @Override
        public TimeRange around(LocalDate date, ZoneId zone) {
            LocalDate monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
            return between(monday, monday.plusWeeks(1), zone);
        }
    };

    public abstract TimeRange around(LocalDate date, ZoneId zone);

    // atStartOfDay(zone) handles DST days correctly (they last 23 or 25 hours).
    private static TimeRange between(LocalDate firstDay, LocalDate dayAfterLast, ZoneId zone) {
        return new TimeRange(
                firstDay.atStartOfDay(zone).toInstant(),
                dayAfterLast.atStartOfDay(zone).toInstant());
    }
}
