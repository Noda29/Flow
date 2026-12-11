package app.flow.shared.domain;

import java.time.Instant;

/** Something that happened in a module and that other modules may react to (Observer). */
public interface DomainEvent {

    Instant occurredAt();
}
