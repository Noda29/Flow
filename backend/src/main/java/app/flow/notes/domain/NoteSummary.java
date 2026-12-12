package app.flow.notes.domain;

import java.time.Instant;

/** A note in the list: title, the start of the text, and when it was last edited. */
public record NoteSummary(Long id, String title, String preview, Long courseId, Instant updatedAt) {}
