package app.flow.learning.application;

import app.flow.learning.domain.AttendanceStatus;

/** One line of a bulk attendance update: the new mark of one student. {@code note} is optional. */
public record AttendanceMarkCommand(Long studentId, AttendanceStatus status, String note) {}
