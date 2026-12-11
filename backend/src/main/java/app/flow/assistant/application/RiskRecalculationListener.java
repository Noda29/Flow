package app.flow.assistant.application;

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
 * Observer: recalculates risk after task changes have been committed. Runs in its own transaction; a failure is
 * logged and swallowed, because the user's change is already saved and must not turn into an error response.
 */
@Component
class RiskRecalculationListener {

    private static final Logger log = LoggerFactory.getLogger(RiskRecalculationListener.class);

    private final RiskService risks;

    RiskRecalculationListener(RiskService risks) {
        this.risks = risks;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(TaskCreated event) {
        event.studentIds().forEach(this::recalculate);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void on(AssignmentStatusChanged event) {
        recalculate(event.studentId());
    }

    private void recalculate(Long studentId) {
        try {
            risks.recalculateForStudent(studentId);
        } catch (RuntimeException ex) {
            log.warn("Risk recalculation for student {} failed", studentId, ex);
        }
    }
}
