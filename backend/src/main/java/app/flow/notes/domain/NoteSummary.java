package app.flow.notes.domain;

import java.time.Instant;
import java.util.List;

/** A note in the list: title, the start of the text, pin, tags, and when it was last edited. */
public record NoteSummary(
        Long id, String title, String preview, Long courseId, boolean pinned, List<String> tags, Instant updatedAt) {}
