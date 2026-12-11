package app.flow.learning.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.Test;

class SchedulePeriodTest {

    private static final ZoneId BISHKEK = ZoneId.of("Asia/Bishkek"); // UTC+6, no DST

    @Test
    void should_coverLocalMidnightToMidnight_when_day() {
        TimeRange range = SchedulePeriod.DAY.around(LocalDate.of(2026, 5, 20), BISHKEK);

        assertThat(range.from()).isEqualTo(Instant.parse("2026-05-19T18:00:00Z"));
        assertThat(range.to()).isEqualTo(Instant.parse("2026-05-20T18:00:00Z"));
    }

    @Test
    void should_startOnMonday_when_weekRequestedForWednesday() {
        // 2026-05-20 is a Wednesday; the week is 18 (Mon) .. 24 (Sun) May.
        TimeRange range = SchedulePeriod.WEEK.around(LocalDate.of(2026, 5, 20), BISHKEK);

        assertThat(range.from()).isEqualTo(Instant.parse("2026-05-17T18:00:00Z"));
        assertThat(Duration.between(range.from(), range.to())).isEqualTo(Duration.ofDays(7));
    }

    @Test
    void should_keepSameWeek_when_dateIsSunday() {
        TimeRange fromSunday = SchedulePeriod.WEEK.around(LocalDate.of(2026, 5, 24), BISHKEK);
        TimeRange fromMonday = SchedulePeriod.WEEK.around(LocalDate.of(2026, 5, 18), BISHKEK);

        assertThat(fromSunday).isEqualTo(fromMonday);
    }

    @Test
    void should_last23Hours_when_dayHasDstSwitch() {
        // Berlin moves clocks forward on 2026-03-29: the local day is one hour shorter.
        TimeRange range = SchedulePeriod.DAY.around(LocalDate.of(2026, 3, 29), ZoneId.of("Europe/Berlin"));

        assertThat(Duration.between(range.from(), range.to())).isEqualTo(Duration.ofHours(23));
    }
}
