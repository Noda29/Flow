package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.flow.assistant.domain.EarliestDeadlinePlanning;
import app.flow.assistant.domain.HighestRiskPlanning;
import app.flow.assistant.domain.PlanningMode;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.ScorerKind;
import app.flow.assistant.domain.StoredRisk;
import app.flow.assistant.domain.StudyPlan;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlanningServiceTest {

    private static final ZoneId BISHKEK = ZoneId.of("Asia/Bishkek");
    // 20:00 UTC on Sunday = 02:00 on Monday in Bishkek: the plan must start on Monday.
    private static final Instant NOW = Instant.parse("2026-12-13T20:00:00Z");

    private final RiskService risks = mock(RiskService.class);

    @Test
    void should_startPlanOnLocalToday_when_planning() {
        when(risks.risksOf(7L))
                .thenReturn(List.of(new StoredRisk(
                        1L, 10L, "Эссе", NOW.plusSeconds(86_400 * 3), RiskScore.of(0.5, ScorerKind.RULE_BASED), NOW)));
        PlanningService service = new PlanningService(
                List.of(new EarliestDeadlinePlanning(), new HighestRiskPlanning()),
                risks,
                Clock.fixed(NOW, ZoneOffset.UTC),
                BISHKEK);

        StudyPlan plan = service.plan(7L, PlanningMode.EARLIEST_DEADLINE, 3, 2);

        assertThat(plan.days().getFirst().day()).isEqualTo(LocalDate.of(2026, 12, 14));
        assertThat(plan.days().getFirst().entries())
                .singleElement()
                .extracting(e -> e.title())
                .isEqualTo("Эссе");
    }

    @Test
    void should_failAtStartup_when_aModeHasNoStrategy() {
        assertThatThrownBy(() ->
                        new PlanningService(List.of(new HighestRiskPlanning()), risks, Clock.systemUTC(), BISHKEK))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("EARLIEST_DEADLINE");
    }
}
