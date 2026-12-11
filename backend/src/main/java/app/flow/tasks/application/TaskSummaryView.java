package app.flow.tasks.application;

import app.flow.tasks.domain.TaskKind;

/** The few facts other modules (e.g. notifications) need about a task. */
public record TaskSummaryView(Long taskId, TaskKind kind, String title, Long authorId) {}
