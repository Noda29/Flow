package app.flow.calendar.application;

import app.flow.calendar.domain.CalendarEvent;
import app.flow.calendar.domain.EventScope;
import java.time.Instant;

public record EventView(
        Long id,
        EventScope scope,
        String title,
        String description,
        Instant startsAt,
        Instant endsAt,
        Long ownerId,
        Long groupId) {

    static EventView of(CalendarEvent e) {
        return new EventView(
                e.getId(),
                e.getScope(),
                e.getTitle(),
                e.getDescription(),
                e.getStartsAt(),
                e.getEndsAt(),
                e.getOwnerId(),
                e.getGroupId());
    }
}
