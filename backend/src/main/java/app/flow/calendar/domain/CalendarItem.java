package app.flow.calendar.domain;

import java.time.Instant;

/** One row of the timeline: a lesson, a task deadline or an event ({@code itemType}), with its subtype. */
public record CalendarItem(
        String itemType, Long sourceId, String title, String subtype, Instant startsAt, Instant endsAt) {}
