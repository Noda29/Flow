package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class HighestRiskPlanningTest extends PlanningStrategyContractTest {

    @Override
    protected PlanningStrategy strategy() {
        return new HighestRiskPlanning();
    }

    @Test
    void should_planRiskiestFirst_when_deadlinesDiffer() {
        StudyPlan plan = strategy()
                .plan(List.of(candidate(1, 5, 0.9), candidate(2, 1, 0.1), candidate(3, 3, 0.5)), TODAY, 3, 1, BISHKEK);

        assertThat(plan.days())
                .extracting(d -> d.entries().getFirst().assignmentId())
                .containsExactly(1L, 3L, 2L);
    }

    @Test
    void should_preferNearerDeadline_when_risksEqual() {
        StudyPlan plan = strategy().plan(List.of(candidate(1, 4, 0.5), candidate(2, 2, 0.5)), TODAY, 2, 1, BISHKEK);

        assertThat(plan.days().getFirst().entries().getFirst().assignmentId()).isEqualTo(2L);
    }
}
