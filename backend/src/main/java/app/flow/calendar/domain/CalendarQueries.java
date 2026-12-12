package app.flow.calendar.domain;

import java.time.Instant;
import java.util.List;

/** Read side over {@code v_calendar_items} (native SQL in {@code calendar.infra}). */
public interface CalendarQueries {

    /** Items overlapping {@code [from, to)} that the audience may see, by start time. */
    List<CalendarItem> itemsBetween(Audience audience, Instant from, Instant to);

    /** The next {@code limit} items starting at or after {@code from}. */
    List<CalendarItem> upcoming(Audience audience, Instant from, int limit);
}
