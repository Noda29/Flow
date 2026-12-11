package app.flow.tasks.domain.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class BestNGradingStrategyTest extends GradingStrategyContractTest {

    @Override
    protected GradingStrategy strategy() {
        return new BestNGradingStrategy(2);
    }

    @Test
    void should_averageOnlyBestN_when_moreWorksThanN() {
        // 90 %, 50 %, 70 % -> best two: 90 and 70 -> 80
        List<GradedWork> works = List.of(GradedWork.of(9, 10), GradedWork.of(5, 10), GradedWork.of(7, 10));

        assertThat(strategy().finalPercent(works))
                .hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("80"));
    }

    @Test
    void should_dropMissedWork_when_itIsAmongTheWorst() {
        List<GradedWork> works = List.of(GradedWork.of(10, 10), GradedWork.of(0, 10), GradedWork.of(5, 5));

        assertThat(strategy().finalPercent(works))
                .hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("100"));
    }

    @Test
    void should_equalSimpleAverage_when_nNotSmallerThanCount() {
        List<GradedWork> works = List.of(GradedWork.of(9, 10), GradedWork.of(5, 10), GradedWork.of(7, 10));

        assertThat(new BestNGradingStrategy(3).finalPercent(works))
                .isEqualTo(new SimpleGradingStrategy().finalPercent(works));
        assertThat(new BestNGradingStrategy(10).finalPercent(works))
                .isEqualTo(new SimpleGradingStrategy().finalPercent(works));
    }

    @Test
    void should_reject_when_nLessThanOne() {
        assertThatThrownBy(() -> new BestNGradingStrategy(0)).isInstanceOf(IllegalArgumentException.class);
    }
}
