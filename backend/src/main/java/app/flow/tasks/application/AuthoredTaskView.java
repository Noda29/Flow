package app.flow.tasks.application;

import app.flow.tasks.domain.TaskKind;
import java.time.Instant;

/** A task in its author's list, with progress counters. */
public record AuthoredTaskView(
        Long taskId,
        TaskKind kind,
        String title,
        Long courseId,
        String subjectName,
        Instant deadline,
        int assigned,
        int submitted,
        int done) {}
