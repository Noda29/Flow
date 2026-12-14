package app.flow.assistant.application;

import app.flow.tasks.domain.event.AssignmentStatusChanged;
import app.flow.tasks.domain.event.TaskCreated;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Observer: recalculates risk after task changes have been committed, synchronously, in the thread of the request.
 *
 * <p>Each student gets a transaction of their own ({@code REQUIRES_NEW}): one shared transaction for the whole loop
 * would be marked rollback-only by the first failure and silently undo the other students' results too. A failure is
 * logged and swallowed, because the user's change is already saved and must not turn into an error response.
 */
@Component
class RiskRecalculationListener {

    private static final Logger log = LoggerFactory.getLogger(RiskRecalculationListener.class);

    private final RiskService risks;
    private final TransactionTemplate perStudent;

    RiskRecalculationListener(RiskService risks, PlatformTransactionManager transactionManager) {
        this.risks = risks;
        this.perStudent = new TransactionTemplate(transactionManager);
        // AFTER_COMMIT: the finished transaction is still bound to the thread, so a new one is needed to write.
        this.perStudent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(TaskCreated event) {
        event.studentIds().forEach(this::recalculate);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(AssignmentStatusChanged event) {
        recalculate(event.studentId());
    }

    private void recalculate(Long studentId) {
        try {
            perStudent.executeWithoutResult(status -> risks.recalculateForStudent(studentId));
        } catch (RuntimeException ex) {
            log.warn("Risk recalculation for student {} failed", studentId, ex);
        }
    }
}
