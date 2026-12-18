package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RiskFeaturesTest {

    @Test
    void should_keepNamesOrder_when_convertedToArrayAndBack() {
        double[] values = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15};

        RiskFeatures features = RiskFeatures.of(42L, values);

        assertThat(features.toArray())
                .containsExactly(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f, 11f, 12f, 13f, 14f, 15f);
        assertThat(features.daysGiven()).isEqualTo(1);
        assertThat(features.pastScoreRatio()).isEqualTo(10);
        assertThat(features.attendanceRate30d()).isEqualTo(11);
        assertThat(features.recentAbsentCount()).isEqualTo(12);
        assertThat(features.reworkCount()).isEqualTo(13);
        assertThat(features.lessonsUntilDeadline()).isEqualTo(14);
        assertThat(features.coursePastScoreRatio()).isEqualTo(15);
        assertThat(RiskFeatures.NAMES).hasSize(values.length).doesNotHaveDuplicates();
    }

    @Test
    void should_reject_when_wrongNumberOfValues() {
        assertThatThrownBy(() -> RiskFeatures.of(1L, new double[10])).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RiskFeatures.of(1L, new double[16])).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_roundToFourDecimals_when_builtFromDatabaseValues() {
        double[] values = new double[RiskFeatures.NAMES.size()];
        values[1] = 47.999_996_1; // hours_left a few milliseconds before 48 h
        values[8] = 1.0 / 3; // past_late_ratio
        values[10] = 0.123_46; // attendance_rate_30d

        RiskFeatures features = RiskFeatures.ofRounded(7L, values);

        assertThat(features.assignmentId()).isEqualTo(7L);
        assertThat(features.hoursLeft()).isEqualTo(48.0);
        assertThat(features.pastLateRatio()).isEqualTo(0.3333);
        assertThat(features.attendanceRate30d()).isEqualTo(0.1235);
    }
}
