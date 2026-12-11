package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.RiskScorer;
import app.flow.assistant.domain.ScorerKind;
import org.junit.jupiter.api.Test;

class FallbackRiskScorerTest {

    private static final RiskFeatures FEATURES = RiskFeatures.of(1L, new double[10]);
    private static final RiskScore FROM_MODEL = RiskScore.of(0.7, ScorerKind.ONNX);
    private static final RiskScore FROM_RULES = RiskScore.of(0.2, ScorerKind.RULE_BASED);

    private final RiskScorer primary = mock(RiskScorer.class);
    private final RiskScorer fallback = mock(RiskScorer.class);
    private final FallbackRiskScorer scorer = new FallbackRiskScorer(primary, fallback);

    @Test
    void should_usePrimary_when_itWorks() {
        when(primary.isAvailable()).thenReturn(true);
        when(primary.score(FEATURES)).thenReturn(FROM_MODEL);

        assertThat(scorer.score(FEATURES)).isEqualTo(FROM_MODEL);
        verify(fallback, never()).score(any());
    }

    @Test
    void should_skipPrimary_when_unavailable() {
        when(primary.isAvailable()).thenReturn(false);
        when(fallback.score(FEATURES)).thenReturn(FROM_RULES);

        assertThat(scorer.score(FEATURES)).isEqualTo(FROM_RULES);
        verify(primary, never()).score(any());
    }

    @Test
    void should_fallBack_when_primaryFails() {
        when(primary.isAvailable()).thenReturn(true);
        when(primary.score(FEATURES)).thenThrow(new IllegalStateException("ONNX inference failed"));
        when(fallback.score(FEATURES)).thenReturn(FROM_RULES);

        assertThat(scorer.score(FEATURES)).isEqualTo(FROM_RULES);
    }
}
