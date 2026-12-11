package app.flow.tasks.domain.event;

import app.flow.shared.domain.DomainEvent;
import app.flow.tasks.domain.TaskKind;
import java.time.Instant;
import java.util.List;

/** A task was created and assigned to these students. */
public record TaskCreated(Long taskId, TaskKind kind, Long authorId, List<Long> studentIds, Instant occurredAt)
        implements DomainEvent {

    public TaskCreated {
        studentIds = List.copyOf(studentIds);
    }
}
