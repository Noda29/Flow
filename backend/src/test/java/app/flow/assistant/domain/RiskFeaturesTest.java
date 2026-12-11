package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RiskFeaturesTest {

    @Test
    void should_keepNamesOrder_when_convertedToArrayAndBack() {
        double[] values = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10};

        RiskFeatures features = RiskFeatures.of(42L, values);

        assertThat(features.toArray()).containsExactly(1f, 2f, 3f, 4f, 5f, 6f, 7f, 8f, 9f, 10f);
        assertThat(features.daysGiven()).isEqualTo(1);
        assertThat(features.pastScoreRatio()).isEqualTo(10);
        assertThat(RiskFeatures.NAMES).hasSize(values.length);
    }

    @Test
    void should_reject_when_wrongNumberOfValues() {
        assertThatThrownBy(() -> RiskFeatures.of(1L, new double[9])).isInstanceOf(IllegalArgumentException.class);
    }
}
