package app.flow.assistant.application;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Recalculates one student's risks in a transaction of their own ({@code REQUIRES_NEW}), for loops over many
 * students: one shared transaction would be marked rollback-only by the first failure and silently undo the other
 * students' results too. A failure is logged and reported as {@code false}, never thrown.
 *
 * <p>Used after task changes ({@link RiskRecalculationListener}) and by schedule ({@link RiskRefreshJob}).
 */
@Component
class StudentRiskRecalculator {

    private static final Logger log = LoggerFactory.getLogger(StudentRiskRecalculator.class);

    private final RiskService risks;
    private final TransactionTemplate perStudent;

    StudentRiskRecalculator(RiskService risks, PlatformTransactionManager transactionManager) {
        this.risks = risks;
        this.perStudent = new TransactionTemplate(transactionManager);
        // After a commit the finished transaction is still bound to the thread, so a new one is needed to write.
        this.perStudent.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    boolean recalculate(Long studentId) {
        try {
            perStudent.executeWithoutResult(status -> risks.recalculateForStudent(studentId));
            return true;
        } catch (RuntimeException ex) {
            log.warn("Risk recalculation for student {} failed", studentId, ex);
            return false;
        }
    }
}
