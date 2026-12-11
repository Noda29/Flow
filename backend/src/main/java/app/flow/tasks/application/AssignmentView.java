package app.flow.tasks.application;

import app.flow.tasks.domain.TaskStatus;
import java.math.BigDecimal;

/** One student's progress on a task; {@code score} is hidden ({@code null}) from other students. */
public record AssignmentView(PersonView student, TaskStatus status, BigDecimal score) {}
