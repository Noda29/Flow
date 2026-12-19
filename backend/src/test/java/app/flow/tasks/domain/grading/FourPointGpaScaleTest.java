package app.flow.tasks.domain.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** The 4.0 scale: letter bands and the average over courses. */
class FourPointGpaScaleTest {

    private final GpaScale scale = new FourPointGpaScale();

    @ParameterizedTest
    @CsvSource({"100, 4", "90, 4", "89.99, 3", "80, 3", "79.5, 2", "70, 2", "69, 1", "60, 1", "59.99, 0", "0, 0"})
    void should_givePointsOfTheBand_when_percentIsAtOrAboveItsLowerBound(String percent, int points) {
        assertThat(scale.pointsFor(new BigDecimal(percent))).isEqualByComparingTo(BigDecimal.valueOf(points));
    }

    @Test
    void should_refusePercent_when_outsideZeroToHundred() {
        assertThatThrownBy(() -> scale.pointsFor(new BigDecimal("-1"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> scale.pointsFor(new BigDecimal("100.01")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_averagePointsWithTwoDecimals_when_severalCourses() {
        // 4 + 3 + 3 = 10 over 3 courses = 3.333... -> 3.33
        assertThat(scale.average(List.of(new BigDecimal("95"), new BigDecimal("85"), new BigDecimal("80"))))
                .hasValueSatisfying(gpa -> assertThat(gpa).isEqualByComparingTo("3.33"));
    }

    @Test
    void should_haveNoAverage_when_noCourseIsGraded() {
        assertThat(scale.average(List.of())).isEmpty();
        assertThat(scale.maxPoints()).isEqualByComparingTo("4.0");
    }
}
