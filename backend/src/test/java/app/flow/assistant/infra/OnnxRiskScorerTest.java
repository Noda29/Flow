package app.flow.assistant.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.assistant.application.FallbackRiskScorer;
import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RuleBasedRiskScorer;
import app.flow.assistant.domain.ScorerKind;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.ClassPathResource;

/** Without a real model (the ML team delivers it) the scorer must degrade, never break the application. */
class OnnxRiskScorerTest {

    private static final RiskFeatures FEATURES = new RiskFeatures(1L, 14, 168, 1, 10, 0, 1, 1, 0, 0, 1, 1, 0, 0, 0, 1);

    @Test
    void should_beUnavailable_when_modelFileMissing() {
        OnnxRiskScorer scorer = OnnxRiskScorer.load(new ClassPathResource("models/missing.onnx"), "output_probability");

        assertThat(scorer.isAvailable()).isFalse();
        assertThatThrownBy(() -> scorer.score(FEATURES)).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void should_beUnavailableWithoutThrowing_when_fileIsNotAModel() {
        ByteArrayResource garbage = new ByteArrayResource("not an onnx model".getBytes(StandardCharsets.UTF_8)) {
            @Override
            public boolean exists() {
                return true;
            }
        };

        try (OnnxRiskScorer scorer = OnnxRiskScorer.load(garbage, "output_probability")) {
            assertThat(scorer.isAvailable()).isFalse();
        }
    }

    @Test
    void should_answerWithRules_when_decoratedScorerHasNoModel() {
        FallbackRiskScorer scorer = new FallbackRiskScorer(OnnxRiskScorer.unavailable(), new RuleBasedRiskScorer());

        assertThat(scorer.score(FEATURES).scorer()).isEqualTo(ScorerKind.RULE_BASED);
    }
}
