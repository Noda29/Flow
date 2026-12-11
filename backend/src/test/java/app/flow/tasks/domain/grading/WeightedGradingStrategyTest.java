package app.flow.tasks.domain.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class WeightedGradingStrategyTest extends GradingStrategyContractTest {

    @Override
    protected GradingStrategy strategy() {
        return new WeightedGradingStrategy();
    }

    @Test
    void should_weighWorks_when_examCountsMore() {
        // exam 75 % × 40 + lab 100 % × 20 + lab 50 % × 20 + project 90 % × 20 = 78 / 100
        List<GradedWork> works = List.of(
                GradedWork.of(30, 40, 40),
                GradedWork.of(10, 10, 20),
                GradedWork.of(5, 10, 20),
                GradedWork.of(18, 20, 20));

        assertThat(strategy().finalPercent(works))
                .hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("78"));
    }

    @Test
    void should_treatWeightsAsRelative_when_allScaled() {
        List<GradedWork> small = List.of(GradedWork.of(9, 10, 1), GradedWork.of(3, 10, 2));
        List<GradedWork> large = List.of(GradedWork.of(9, 10, 10), GradedWork.of(3, 10, 20));

        assertThat(strategy().finalPercent(large)).isEqualTo(strategy().finalPercent(small));
    }

    @Test
    void should_equalSimpleAverage_when_weightsEqual() {
        List<GradedWork> works = List.of(GradedWork.of(8, 10, 5), GradedWork.of(6, 10, 5), GradedWork.of(10, 20, 5));

        assertThat(strategy().finalPercent(works)).isEqualTo(new SimpleGradingStrategy().finalPercent(works));
    }
}
