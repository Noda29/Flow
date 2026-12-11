package app.flow.calendar.application;

import app.flow.calendar.domain.EventScope;
import java.time.Instant;

/** {@code groupId} only for GROUP events. */
public record CreateEventCommand(
        EventScope scope, String title, String description, Instant startsAt, Instant endsAt, Long groupId) {}
