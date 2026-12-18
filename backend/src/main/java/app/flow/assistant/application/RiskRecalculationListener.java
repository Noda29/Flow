package app.flow.assistant.application;

import app.flow.tasks.domain.event.AssignmentStatusChanged;
import app.flow.tasks.domain.event.TaskCreated;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Observer: recalculates risk after task changes have been committed, synchronously, in the thread of the request.
 * Each student is recalculated in a transaction of their own, and a failure is only logged, because the user's change
 * is already saved and must not turn into an error response (see {@link StudentRiskRecalculator}).
 */
@Component
class RiskRecalculationListener {

    private final StudentRiskRecalculator recalculator;

    RiskRecalculationListener(StudentRiskRecalculator recalculator) {
        this.recalculator = recalculator;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(TaskCreated event) {
        event.studentIds().forEach(recalculator::recalculate);
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void on(AssignmentStatusChanged event) {
        recalculator.recalculate(event.studentId());
    }
}
