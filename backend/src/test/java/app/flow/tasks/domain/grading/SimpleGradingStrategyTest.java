package app.flow.tasks.domain.grading;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class SimpleGradingStrategyTest extends GradingStrategyContractTest {

    @Override
    protected GradingStrategy strategy() {
        return new SimpleGradingStrategy();
    }

    @Test
    void should_averagePercents_when_maximumsDiffer() {
        // 80 %, 60 %, 50 % -> 63.333... -> 63.33
        List<GradedWork> works = List.of(GradedWork.of(8, 10), GradedWork.of(6, 10), GradedWork.of(10, 20));

        assertThat(strategy().finalPercent(works))
                .hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("63.33"));
    }

    @Test
    void should_ignoreWeights_when_averaging() {
        List<GradedWork> works = List.of(GradedWork.of(10, 10, 100), GradedWork.of(0, 10, 1));

        assertThat(strategy().finalPercent(works))
                .hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("50"));
    }

    @Test
    void should_roundHalfUp_when_resultHasMoreDecimals() {
        // 2/3 = 66.666... -> 66.67
        assertThat(strategy().finalPercent(List.of(GradedWork.of(2, 3))))
                .hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("66.67"));
    }
}
