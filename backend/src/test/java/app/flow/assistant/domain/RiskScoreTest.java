package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class RiskScoreTest {

    @Test
    void should_pickLevelByThresholds_when_created() {
        assertThat(RiskScore.of(0.34, ScorerKind.ONNX).level()).isEqualTo(RiskLevel.LOW);
        assertThat(RiskScore.of(0.35, ScorerKind.ONNX).level()).isEqualTo(RiskLevel.MEDIUM);
        assertThat(RiskScore.of(0.65, ScorerKind.ONNX).level()).isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void should_reject_when_probabilityOutside0And1() {
        assertThatThrownBy(() -> RiskScore.of(1.01, ScorerKind.ONNX)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RiskScore.of(Double.NaN, ScorerKind.ONNX))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> RiskScore.of(-0.01, ScorerKind.RULE_BASED))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_acceptBounds_when_probabilityIsExactly0Or1() {
        assertThat(RiskScore.of(0, ScorerKind.RULE_BASED).level()).isEqualTo(RiskLevel.LOW);
        assertThat(RiskScore.of(1, ScorerKind.RULE_BASED).level()).isEqualTo(RiskLevel.HIGH);
    }

    @Test
    void should_reject_when_levelOrScorerMissing() {
        // The stored row needs both: level for the "high risk" filter, scorer to show ONNX vs rules.
        assertThatThrownBy(() -> new RiskScore(0.5, null, ScorerKind.ONNX))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RiskScore(0.5, RiskLevel.MEDIUM, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
