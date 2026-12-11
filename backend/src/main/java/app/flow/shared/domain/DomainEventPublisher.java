package app.flow.shared.domain;

/**
 * Port for publishing domain events. Listeners that change other data react after the publishing transaction has
 * committed ({@code @TransactionalEventListener(AFTER_COMMIT)}), so they never see changes that were rolled back.
 */
public interface DomainEventPublisher {

    void publish(DomainEvent event);
}
