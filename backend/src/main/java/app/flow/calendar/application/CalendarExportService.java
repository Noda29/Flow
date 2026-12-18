package app.flow.calendar.application;

import app.flow.calendar.domain.CalendarItem;
import app.flow.calendar.domain.CalendarQueries;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Экспорт в календарь": the same items the user sees in the calendar (same visibility rules, same view), rendered as
 * an .ics file for Google Calendar, Outlook or the phone's calendar.
 */
@Service
public class CalendarExportService {

    /** Default range: a week back (to see what was missed) and two months ahead. */
    static final int DAYS_BEFORE = 7;

    static final int DAYS_AFTER = 60;
    /** Longer than the calendar screen (62 days), so the default range fits, but still bounded. */
    static final int MAX_RANGE_DAYS = 92;

    private final CalendarQueries queries;
    private final AudienceResolver audiences;
    private final Clock clock;
    private final ZoneId zone;

    public CalendarExportService(CalendarQueries queries, AudienceResolver audiences, Clock clock, ZoneId zone) {
        this.queries = queries;
        this.audiences = audiences;
        this.clock = clock;
        this.zone = zone;
    }

    /**
     * @param from first day (college time zone), {@code null} = {@value #DAYS_BEFORE} days ago
     * @param to last day, included; {@code null} = {@value #DAYS_AFTER} days ahead
     */
    @Transactional(readOnly = true)
    public String exportIcs(Long userId, LocalDate from, LocalDate to) {
        LocalDate today = LocalDate.now(clock.withZone(zone));
        LocalDate first = from != null ? from : today.minusDays(DAYS_BEFORE);
        LocalDate last = to != null ? to : today.plusDays(DAYS_AFTER);
        if (last.isBefore(first) || first.plusDays(MAX_RANGE_DAYS).isBefore(last)) {
            throw new IllegalArgumentException("Период экспорта: от 1 до " + MAX_RANGE_DAYS + " дней, from <= to");
        }
        List<CalendarItem> items = queries.itemsBetween(
                audiences.of(userId),
                first.atStartOfDay(zone).toInstant(),
                last.plusDays(1).atStartOfDay(zone).toInstant());
        return IcsCalendar.render(items, clock.instant());
    }
}
