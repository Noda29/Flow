package app.flow.notification.application;

import app.flow.assistant.domain.event.RiskBecameHigh;
import app.flow.community.domain.event.DirectMessageSent;
import app.flow.feed.domain.event.PostCommented;
import app.flow.shared.domain.DomainEvent;
import app.flow.tasks.domain.event.AssignmentGraded;
import app.flow.tasks.domain.event.AssignmentStatusChanged;
import app.flow.tasks.domain.event.TaskCreated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Observer: creates notifications after the change that caused them has committed (so nobody is told about a task
 * that was rolled back). Own transaction; failures are logged, never returned to the user whose change succeeded.
 */
@Component
class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final NotificationService service;

    NotificationListener(NotificationService service) {
        this.service = service;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(TaskCreated event) {
        safely(event, () -> service.onTaskCreated(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(AssignmentStatusChanged event) {
        safely(event, () -> service.onStatusChanged(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(RiskBecameHigh event) {
        safely(event, () -> service.onRiskBecameHigh(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(AssignmentGraded event) {
        safely(event, () -> service.onAssignmentGraded(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(DirectMessageSent event) {
        safely(event, () -> service.onDirectMessage(event));
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(PostCommented event) {
        safely(event, () -> service.onPostCommented(event));
    }

    private static void safely(DomainEvent event, Runnable action) {
        try {
            action.run();
        } catch (RuntimeException ex) {
            log.warn("Could not create a notification for {}", event, ex);
        }
    }
}
