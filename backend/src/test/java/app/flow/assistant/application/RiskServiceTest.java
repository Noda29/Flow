package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.assistant.domain.RiskFeatureSource;
import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RiskLevel;
import app.flow.assistant.domain.RiskReasonExplainer;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.RiskScoreRepository;
import app.flow.assistant.domain.RiskScorer;
import app.flow.assistant.domain.ScorerKind;
import app.flow.assistant.domain.StoredRisk;
import app.flow.assistant.domain.event.RiskBecameHigh;
import app.flow.shared.domain.DomainEventPublisher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class RiskServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Duration STALE_AFTER = Duration.ofHours(4);
    private static final RiskFeatures OPEN = new RiskFeatures(1L, 7, 48, 1, 5, 0, 1, 1, 0, 0, 1, 1, 0, 0, 0, 1);
    private static final RiskFeatures DONE = new RiskFeatures(2L, 7, 48, 3, 5, 0, 1, 1, 0, 0, 1, 1, 0, 0, 0, 1);

    private final RiskFeatureSource features = mock(RiskFeatureSource.class);
    private final RiskScoreRepository scores = mock(RiskScoreRepository.class);
    private final RiskScorer scorer = mock(RiskScorer.class);
    private final DomainEventPublisher events = mock(DomainEventPublisher.class);
    private final RiskService service = new RiskService(
            features, scores, scorer, events, new RiskReasonExplainer(), STALE_AFTER, Clock.fixed(NOW, ZoneOffset.UTC));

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
    void should_announceHighRiskOnlyOnce_when_levelReachesHigh() {
        RiskFeatures second = new RiskFeatures(3L, 7, 48, 1, 5, 0, 1, 1, 0, 0, 1, 1, 0, 0, 0, 1);
        when(features.ofStudent(7L)).thenReturn(List.of(OPEN, second));
        when(scorer.score(any())).thenReturn(RiskScore.of(0.9, ScorerKind.RULE_BASED));
        when(scores.levelsOfStudent(7L)).thenReturn(Map.of(1L, RiskLevel.MEDIUM, 3L, RiskLevel.HIGH));

        service.recalculateForStudent(7L);

        // Assignment 1 rose to HIGH; assignment 3 already was HIGH and is not announced again.
        verify(events).publish(new RiskBecameHigh(1L, 7L, 0.9, NOW));
        verify(events, times(1)).publish(any());
    }

    @Test
    void should_doNothing_when_studentHasNoDeadlines() {
        when(features.ofStudent(7L)).thenReturn(List.of());

        assertThat(service.recalculateForStudent(7L)).isZero();
        verify(scores, never()).save(any(), any(), any());
    }

    @Test
    void should_explainOpenAssignmentsOnly_when_snapshotRequested() {
        RiskFeatures urgent = new RiskFeatures(4L, 7, 10, 0, 5, 0, 1, 1, 0, 0, 1, 1, 0, 0, 0, 1);
        StoredRisk openRisk =
                new StoredRisk(1L, 10L, "Спокойная", NOW.plusSeconds(172_800), RiskScore.of(0.1, ScorerKind.ONNX), NOW);
        StoredRisk urgentRisk =
                new StoredRisk(4L, 40L, "Срочная", NOW.plusSeconds(36_000), RiskScore.of(0.9, ScorerKind.ONNX), NOW);
        when(features.ofStudent(7L)).thenReturn(List.of(OPEN, DONE, urgent));
        when(scores.openOfStudent(7L)).thenReturn(List.of(urgentRisk, openRisk));

        RiskSnapshot snapshot = service.snapshotOf(7L);

        assertThat(snapshot.outdated()).isFalse();
        assertThat(snapshot.reasons()).containsOnlyKeys(1L, 4L);
        assertThat(snapshot.reasonsOf(1L)).isEmpty();
        assertThat(snapshot.reasonsOf(4L)).containsExactly("До дедлайна менее 24 ч", "Задача ещё не взята в работу");
        verify(scorer, never()).score(any());
    }

    @Test
    void should_markSnapshotOutdated_when_deadlinePassedSinceScoringOrEstimateMissingOrOld() {
        when(features.ofStudent(7L)).thenReturn(List.of(OPEN));
        // Estimate is missing altogether.
        when(scores.openOfStudent(7L)).thenReturn(List.of());
        assertThat(service.snapshotOf(7L).outdated()).isTrue();

        // Scored before deadline, and deadline has already passed.
        StoredRisk passed = new StoredRisk(
                1L, 10L, "Просрочено", NOW.minusSeconds(60), RiskScore.of(0.2, ScorerKind.ONNX), NOW.minusSeconds(600));
        when(scores.openOfStudent(7L)).thenReturn(List.of(passed));
        assertThat(service.snapshotOf(7L).outdated()).isTrue();

        // Scored older than staleAfter (4h).
        StoredRisk tooOld = new StoredRisk(
                1L,
                10L,
                "Старое",
                NOW.plusSeconds(86_400),
                RiskScore.of(0.2, ScorerKind.ONNX),
                NOW.minus(STALE_AFTER).minusSeconds(1));
        when(scores.openOfStudent(7L)).thenReturn(List.of(tooOld));
        assertThat(service.snapshotOf(7L).outdated()).isTrue();
    }
}
