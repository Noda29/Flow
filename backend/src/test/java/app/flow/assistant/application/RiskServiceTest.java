package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.assistant.domain.RiskFeatureSource;
import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.RiskScoreRepository;
import app.flow.assistant.domain.RiskScorer;
import app.flow.assistant.domain.ScorerKind;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.Test;

class RiskServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final RiskFeatures OPEN = new RiskFeatures(1L, 7, 48, 1, 5, 0, 1, 1, 0, 0, 1);
    private static final RiskFeatures DONE = new RiskFeatures(2L, 7, 48, 3, 5, 0, 1, 1, 0, 0, 1);

    private final RiskFeatureSource features = mock(RiskFeatureSource.class);
    private final RiskScoreRepository scores = mock(RiskScoreRepository.class);
    private final RiskScorer scorer = mock(RiskScorer.class);
    private final RiskService service = new RiskService(features, scores, scorer, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void should_scoreOpenAndForgetDone_when_recalculatingStudent() {
        RiskScore score = RiskScore.of(0.4, ScorerKind.RULE_BASED);
        when(features.ofStudent(7L)).thenReturn(List.of(OPEN, DONE));
        when(scorer.score(OPEN)).thenReturn(score);

        assertThat(service.recalculateForStudent(7L)).isEqualTo(1);

        verify(scores).save(1L, score, NOW);
        verify(scores).delete(2L);
        verify(scorer, never()).score(DONE);
    }

    @Test
    void should_doNothing_when_studentHasNoDeadlines() {
        when(features.ofStudent(7L)).thenReturn(List.of());

        assertThat(service.recalculateForStudent(7L)).isZero();
        verify(scores, never()).save(any(), any(), any());
    }
}
