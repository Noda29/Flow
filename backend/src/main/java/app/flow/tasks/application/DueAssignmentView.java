package app.flow.tasks.application;

import java.time.Instant;

/** Work a student still owes, with a deadline coming soon (for reminders in other modules). */
public record DueAssignmentView(Long taskId, Long assignmentId, Long studentId, String title, Instant deadline) {}
