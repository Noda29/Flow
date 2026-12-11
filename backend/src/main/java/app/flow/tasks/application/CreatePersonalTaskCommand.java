package app.flow.tasks.application;

import java.time.Instant;

/** A student's own task; course and deadline are optional. */
public record CreatePersonalTaskCommand(String title, String description, Long courseId, Instant deadline) {}
