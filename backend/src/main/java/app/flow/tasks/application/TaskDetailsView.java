package app.flow.tasks.application;

import app.flow.tasks.domain.TaskKind;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/** Everything about one task that the viewer (author or assignee) may see. */
public record TaskDetailsView(
        Long taskId,
        TaskKind kind,
        String title,
        String description,
        Long courseId,
        String subjectName,
        Long lessonId,
        Instant deadline,
        boolean requiresReview,
        BigDecimal maxScore,
        PersonView author,
        List<AssignmentView> assignments) {}
