package app.flow.calendar.application;

import app.flow.calendar.domain.Audience;
import app.flow.calendar.domain.CalendarEvent;
import app.flow.calendar.domain.CalendarEventRepository;
import app.flow.calendar.domain.CalendarItem;
import app.flow.calendar.domain.CalendarQueries;
import app.flow.calendar.domain.EventScope;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiPredicate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The calendar of the current user and their own events. Dates are local to the college time zone. */
@Service
public class CalendarService {

    static final int MAX_RANGE_DAYS = 62;
    static final int MAX_UPCOMING = 20;

    private final CalendarEventRepository events;
    private final CalendarQueries queries;
    private final AudienceResolver audiences;
    private final Clock clock;
    private final ZoneId zone;

    /** Who may publish an event of each scope (the group id is only used for GROUP). */
    private final Map<EventScope, BiPredicate<Audience, Long>> mayPublish = new EnumMap<>(EventScope.class);

    public CalendarService(
            CalendarEventRepository events,
            CalendarQueries queries,
            AudienceResolver audiences,
            Clock clock,
            ZoneId zone) {
        this.events = events;
        this.queries = queries;
        this.audiences = audiences;
        this.clock = clock;
        this.zone = zone;
        mayPublish.put(EventScope.PERSONAL, (audience, group) -> true);
        mayPublish.put(
                EventScope.GROUP,
                (audience, group) -> audience.managedGroupIds().contains(group));
        mayPublish.put(EventScope.COLLEGE, (audience, group) -> audience.publishesCollegeEvents());
    }

    /** Everything visible from {@code from} to {@code to}, both days included. */
    @Transactional(readOnly = true)
    public List<CalendarItem> items(Long userId, LocalDate from, LocalDate to) {
        if (to.isBefore(from) || from.plusDays(MAX_RANGE_DAYS).isBefore(to)) {
            throw new IllegalArgumentException("Период: от 1 до " + MAX_RANGE_DAYS + " дней, from <= to");
        }
        return queries.itemsBetween(
                audiences.of(userId),
                from.atStartOfDay(zone).toInstant(),
                to.plusDays(1).atStartOfDay(zone).toInstant());
    }

    /** «Ближайшие события» from now on. */
    @Transactional(readOnly = true)
    public List<CalendarItem> upcoming(Long userId, int limit) {
        if (limit < 1 || limit > MAX_UPCOMING) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_UPCOMING);
        }
        return queries.upcoming(audiences.of(userId), clock.instant(), limit);
    }

    @Transactional
    public EventView create(Long userId, CreateEventCommand command) {
        if (command.scope() == null) {
            throw new IllegalArgumentException("scope must not be null");
        }
        // Checked before the permission table: immutable sets throw NullPointerException on contains(null).
        if (command.scope() == EventScope.GROUP && command.groupId() == null) {
            throw new IllegalArgumentException("groupId is required for GROUP events");
        }
        if (!mayPublish.get(command.scope()).test(audiences.of(userId), command.groupId())) {
            throw new ForbiddenException("Нет прав создавать события вида " + command.scope());
        }
        CalendarEvent event = new CalendarEvent(
                command.scope(),
                command.title(),
                command.description(),
                command.startsAt(),
                command.endsAt(),
                userId,
                command.groupId(),
                clock.instant());
        return EventView.of(events.save(event));
    }

    @Transactional
    public EventView update(
            Long userId, Long eventId, String title, String description, Instant startsAt, Instant endsAt) {
        CalendarEvent event = requireOwn(userId, eventId);
        event.edit(title, description, startsAt, endsAt);
        return EventView.of(event);
    }

    @Transactional
    public void delete(Long userId, Long eventId) {
        events.delete(requireOwn(userId, eventId));
    }

    private CalendarEvent requireOwn(Long userId, Long eventId) {
        CalendarEvent event =
                events.findById(eventId).orElseThrow(() -> new NotFoundException("Событие " + eventId + " не найдено"));
        if (!event.isOwnedBy(userId)) {
            throw new ForbiddenException("Изменять событие может только его автор");
        }
        return event;
    }
}
