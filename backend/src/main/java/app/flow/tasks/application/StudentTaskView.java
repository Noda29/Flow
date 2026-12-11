package app.flow.tasks.application;

import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskStatus;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** One card of "Мои задачи": the task plus the viewing student's own status and score. */
public record StudentTaskView(
        Long taskId,
        TaskKind kind,
        String title,
        Long courseId,
        String subjectName,
        Instant deadline,
        boolean overdue,
        TaskStatus status,
        BigDecimal score,
        BigDecimal maxScore,
        PersonView author,
        List<PersonView> assignees) {}
