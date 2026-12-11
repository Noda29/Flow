package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class EarliestDeadlinePlanningTest extends PlanningStrategyContractTest {

    @Override
    protected PlanningStrategy strategy() {
        return new EarliestDeadlinePlanning();
    }

    @Test
    void should_planNearestDeadlineFirst_when_risksDiffer() {
        StudyPlan plan = strategy()
                .plan(List.of(candidate(1, 5, 0.9), candidate(2, 1, 0.1), candidate(3, 3, 0.5)), TODAY, 3, 1, BISHKEK);

        assertThat(plan.days())
                .extracting(d -> d.entries().getFirst().assignmentId())
                .containsExactly(2L, 3L, 1L);
    }

    @Test
    void should_preferRiskierTask_when_deadlinesEqual() {
        StudyPlan plan = strategy().plan(List.of(candidate(1, 2, 0.2), candidate(2, 2, 0.8)), TODAY, 2, 1, BISHKEK);

        assertThat(plan.days().getFirst().entries().getFirst().assignmentId()).isEqualTo(2L);
    }
}
