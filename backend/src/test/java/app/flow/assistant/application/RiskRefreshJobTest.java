package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.SimpleTransactionStatus;

class RiskRefreshJobTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final RiskService risks = mock(RiskService.class);
    private final PlatformTransactionManager transactions = mock(PlatformTransactionManager.class);
    private final RiskRefreshJob job = new RiskRefreshJob(
            risks,
            new StudentRiskRecalculator(risks, transactions),
            Duration.ofHours(4),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void should_recalculateStudentsWithOldEstimates_when_run() {
        when(transactions.getTransaction(any())).thenAnswer(inv -> new SimpleTransactionStatus());
        when(risks.studentsWithStaleRisks(NOW.minus(Duration.ofHours(4)))).thenReturn(List.of(1L, 2L));

        assertThat(job.run()).isEqualTo(2);

        verify(risks).recalculateForStudent(1L);
        verify(risks).recalculateForStudent(2L);
    }

    @Test
    void should_goOnWithOthers_when_oneStudentFails() {
        when(transactions.getTransaction(any())).thenAnswer(inv -> new SimpleTransactionStatus());
        when(risks.studentsWithStaleRisks(any())).thenReturn(List.of(1L, 2L, 3L));
        when(risks.recalculateForStudent(2L)).thenThrow(new IllegalStateException("broken features"));

        assertThat(job.run()).isEqualTo(2);

        verify(risks).recalculateForStudent(3L);
    }

    @Test
    void should_doNothing_when_everyEstimateIsFresh() {
        when(risks.studentsWithStaleRisks(any())).thenReturn(List.of());

        assertThat(job.run()).isZero();
    }
}
