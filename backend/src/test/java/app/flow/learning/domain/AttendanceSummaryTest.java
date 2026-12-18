package app.flow.learning.domain;

import static app.flow.learning.domain.AttendanceStatus.ABSENT;
import static app.flow.learning.domain.AttendanceStatus.EXCUSED;
import static app.flow.learning.domain.AttendanceStatus.LATE;
import static app.flow.learning.domain.AttendanceStatus.PRESENT;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class AttendanceSummaryTest {

    @Test
    void should_countEveryStatus_when_built() {
        AttendanceSummary summary = AttendanceSummary.of(List.of(PRESENT, PRESENT, LATE, EXCUSED, ABSENT));

        assertThat(summary.total()).isEqualTo(5);
        assertThat(summary.count(PRESENT)).isEqualTo(2);
        assertThat(summary.count(LATE)).isEqualTo(1);
        assertThat(summary.count(EXCUSED)).isEqualTo(1);
        assertThat(summary.count(ABSENT)).isEqualTo(1);
        assertThat(summary.attended()).isEqualTo(3);
        assertThat(summary.countable()).isEqualTo(4);
    }

    @Test
    void should_countLateAsAttendedAndSkipExcused_when_computingPercent() {
        // 3 attended (2 present + 1 late) of 4 countable (the excused one is left out) = 75 %.
        AttendanceSummary summary = AttendanceSummary.of(List.of(PRESENT, PRESENT, LATE, EXCUSED, ABSENT));

        assertThat(summary.percent()).isEqualTo(75);
    }

    @Test
    void should_roundToWholePercent_when_fractional() {
        // 2 of 3 = 66.67 % -> 67 %
        assertThat(AttendanceSummary.of(List.of(PRESENT, LATE, ABSENT)).percent())
                .isEqualTo(67);
        // 1 of 3 = 33.33 % -> 33 %
        assertThat(AttendanceSummary.of(List.of(PRESENT, ABSENT, ABSENT)).percent())
                .isEqualTo(33);
    }

    @Test
    void should_be100_when_allAttended() {
        assertThat(AttendanceSummary.of(List.of(PRESENT, LATE)).percent()).isEqualTo(100);
    }

    @Test
    void should_be0_when_allAbsent() {
        assertThat(AttendanceSummary.of(List.of(ABSENT, ABSENT)).percent()).isZero();
    }

    @Test
    void should_haveNoPercent_when_nothingMarked() {
        AttendanceSummary summary = AttendanceSummary.of(List.of());

        assertThat(summary.total()).isZero();
        assertThat(summary.count(PRESENT)).isZero();
        assertThat(summary.percent()).isNull();
    }

    @Test
    void should_haveNoPercent_when_onlyExcusedAbsences() {
        assertThat(AttendanceSummary.of(List.of(EXCUSED, EXCUSED)).percent()).isNull();
    }

    @ParameterizedTest
    @EnumSource(
            value = AttendanceStatus.class,
            names = {"PRESENT", "LATE"})
    void should_countAsAttended_when_studentWasInTheRoom(AttendanceStatus status) {
        assertThat(status.countsAsAttended()).isTrue();
        assertThat(status.isExcused()).isFalse();
    }

    @Test
    void should_notCountAsAttended_when_absentOrExcused() {
        assertThat(ABSENT.countsAsAttended()).isFalse();
        assertThat(ABSENT.isExcused()).isFalse();
        assertThat(EXCUSED.countsAsAttended()).isFalse();
        assertThat(EXCUSED.isExcused()).isTrue();
    }
}
