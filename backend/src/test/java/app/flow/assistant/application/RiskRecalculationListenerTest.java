package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.event.TaskCreated;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.TransactionStatus;
import org.springframework.transaction.support.SimpleTransactionStatus;

class RiskRecalculationListenerTest {

    private final RiskService risks = mock(RiskService.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final RiskRecalculationListener listener =
            new RiskRecalculationListener(new StudentRiskRecalculator(risks, transactions));

    @Test
    void should_rollBackOnlyFailedStudentInOwnTransaction_when_oneOfThemFails() {
        when(transactions.getTransaction(any())).thenAnswer(inv -> new SimpleTransactionStatus());
        when(risks.recalculateForStudent(2L)).thenThrow(new IllegalStateException("broken features"));

        listener.on(new TaskCreated(10L, TaskKind.TEACHER, 99L, List.of(1L, 2L, 3L), Instant.EPOCH));

        // Every student is still recalculated, each in a transaction of their own.
        verify(risks).recalculateForStudent(1L);
        verify(risks).recalculateForStudent(2L);
        verify(risks).recalculateForStudent(3L);
        ArgumentCaptor<TransactionDefinition> definitions = ArgumentCaptor.forClass(TransactionDefinition.class);
        verify(transactions, times(3)).getTransaction(definitions.capture());
        assertThat(definitions.getAllValues())
                .extracting(TransactionDefinition::getPropagationBehavior)
                .containsOnly(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        // Students 1 and 3 are committed; only student 2 is rolled back.
        verify(transactions, times(2)).commit(any(TransactionStatus.class));
        verify(transactions, times(1)).rollback(any(TransactionStatus.class));
    }
}
