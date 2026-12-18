package app.flow.calendar.domain;

import java.time.Instant;

/**
 * One row of the timeline: a lesson, a task deadline or an event ({@code itemType}), with its subtype. The
 * description is set for events only; {@code location} (room code) and {@code topic} for lessons only. Every other
 * combination is null.
 */
public record CalendarItem(
        String itemType,
        Long sourceId,
        String title,
        String subtype,
        Instant startsAt,
        Instant endsAt,
        String description,
        String location,
        String topic) {}
