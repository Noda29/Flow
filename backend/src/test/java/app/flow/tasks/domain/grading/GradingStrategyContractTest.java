package app.flow.tasks.domain.grading;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * What every {@link GradingStrategy} guarantees, whatever its formula (Liskov substitution): a course can switch
 * strategies without the rest of the code noticing anything but the number.
 */
abstract class GradingStrategyContractTest {

    protected abstract GradingStrategy strategy();

    private final List<GradedWork> mixed =
            List.of(GradedWork.of(9, 10, 3), GradedWork.of(4, 10, 1), GradedWork.of(13, 20, 2), GradedWork.of(0, 5, 1));

    @Test
    void should_returnEmpty_when_nothingGraded() {
        assertThat(strategy().finalPercent(List.of())).isEmpty();
    }

    @Test
    void should_return100_when_allFullMarks() {
        assertThat(strategy().finalPercent(List.of(GradedWork.of(10, 10, 2), GradedWork.of(5, 5))))
                .hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("100"));
    }

    @Test
    void should_return0_when_allZero() {
        assertThat(strategy().finalPercent(List.of(GradedWork.of(0, 10), GradedWork.of(0, 5, 3))))
                .hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("0"));
    }

    @Test
    void should_returnThatWorksPercent_when_singleWork() {
        assertThat(strategy().finalPercent(List.of(GradedWork.of(7.5, 10, 4))))
                .hasValueSatisfying(p -> assertThat(p).isEqualByComparingTo("75"));
    }

    @Test
    void should_stayWithin0And100WithTwoDecimals_when_mixedWorks() {
        BigDecimal percent = strategy().finalPercent(mixed).orElseThrow();

        assertThat(percent).isBetween(BigDecimal.ZERO, BigDecimal.valueOf(100));
        assertThat(percent.scale()).isEqualTo(2);
    }

    @Test
    void should_notDependOnOrder_when_worksShuffled() {
        List<GradedWork> reversed = mixed.reversed();

        assertThat(strategy().finalPercent(reversed)).isEqualTo(strategy().finalPercent(mixed));
    }

    @Test
    void should_reject_when_listOrElementMissing() {
        assertThatThrownBy(() -> strategy().finalPercent(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> strategy().finalPercent(Arrays.asList(GradedWork.of(1, 2), null)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
