package app.flow.tasks.domain.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class GradedWorkTest {

    @Test
    void should_computeRatio_when_valid() {
        assertThat(GradedWork.of(7.5, 10).ratio()).isEqualByComparingTo("0.75");
    }

    @Test
    void should_useWeightOne_when_notGiven() {
        assertThat(GradedWork.of(5, 10).weight()).isEqualByComparingTo(BigDecimal.ONE);
    }

    @Test
    void should_acceptZeroAndFullMarks_when_onBoundaries() {
        assertThat(GradedWork.of(0, 10).ratio()).isEqualByComparingTo("0");
        assertThat(GradedWork.of(10, 10).ratio()).isEqualByComparingTo("1");
    }

    @Test
    void should_reject_when_pointsAboveMaximum() {
        assertThatThrownBy(() -> GradedWork.of(11, 10)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_reject_when_pointsNegative() {
        assertThatThrownBy(() -> GradedWork.of(-1, 10)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_reject_when_maximumNotPositive() {
        assertThatThrownBy(() -> GradedWork.of(0, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_reject_when_weightNotPositive() {
        assertThatThrownBy(() -> GradedWork.of(5, 10, 0)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_reject_when_valueMissing() {
        assertThatThrownBy(() -> new GradedWork(null, BigDecimal.TEN, BigDecimal.ONE))
                .isInstanceOf(NullPointerException.class);
    }
}
