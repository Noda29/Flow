package app.flow.analytics.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.YearMonth;
import org.junit.jupiter.api.Test;

class MonthProgressTest {

    private static final YearMonth MARCH = YearMonth.of(2025, 3);

    @Test
    void should_roundPercentHalfUp_when_computed() {
        assertThat(new MonthProgress(MARCH, 1, 3).percent()).isEqualTo(33);
        assertThat(new MonthProgress(MARCH, 2, 3).percent()).isEqualTo(67);
        assertThat(new MonthProgress(MARCH, 0, 0).percent()).isZero();
    }

    @Test
    void should_rejectMoreDoneThanDue_when_created() {
        // The mock-up shows "17 из 5"; the model makes that impossible.
        assertThatThrownBy(() -> new MonthProgress(MARCH, 17, 5)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_rejectNegativeCounts_when_created() {
        assertThatThrownBy(() -> new MonthProgress(MARCH, -1, 5)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new MonthProgress(MARCH, 0, -1)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_be100Percent_when_everythingDone() {
        assertThat(new MonthProgress(MARCH, 5, 5).percent()).isEqualTo(100);
    }
}
