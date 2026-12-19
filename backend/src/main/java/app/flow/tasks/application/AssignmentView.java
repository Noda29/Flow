package app.flow.tasks.application;

import app.flow.tasks.domain.TaskStatus;
import java.math.BigDecimal;

/**
 * One student's progress on a task. {@code score} and the submission ({@code submissionLink},
 * {@code submissionComment}) are hidden ({@code null}) from other students: only the author and the student see them.
 */
public record AssignmentView(
        PersonView student, TaskStatus status, BigDecimal score, String submissionLink, String submissionComment) {}
