package app.flow.assistant.application;

import app.flow.assistant.domain.RiskFeatureSource;
import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RiskLevel;
import app.flow.assistant.domain.RiskReasonExplainer;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.RiskScoreRepository;
import app.flow.assistant.domain.RiskScorer;
import app.flow.assistant.domain.StoredRisk;
import app.flow.assistant.domain.event.RiskBecameHigh;
import app.flow.shared.domain.DomainEventPublisher;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps {@code task_risk_scores} up to date. A student's assignments are always recalculated together: a change in
 * one of them (e.g. finishing it) changes the workload feature of the others. Publishes {@link RiskBecameHigh} when
 * an assignment newly reaches HIGH, so the student is warned once, not on every recalculation.
 */
@Service
public class RiskService {

    private final RiskFeatureSource features;
    private final RiskScoreRepository scores;
    private final RiskScorer scorer;
    private final DomainEventPublisher events;
    private final RiskReasonExplainer explainer;
    private final Duration staleAfter;
    private final Clock clock;

    public RiskService(
            RiskFeatureSource features,
            RiskScoreRepository scores,
            RiskScorer scorer,
            DomainEventPublisher events,
            RiskReasonExplainer explainer,
            @Value("${flow.assistant.risk-refresh.stale-after:PT4H}") Duration staleAfter,
            Clock clock) {
        this.features = features;
        this.scores = scores;
        this.scorer = scorer;
        this.events = events;
        this.explainer = explainer;
        this.staleAfter = staleAfter;
        this.clock = clock;
    }

    /** Scores every open assignment of the student; finished work has no risk left and loses its estimate. */
    @Transactional
    public int recalculateForStudent(Long studentId) {
        Instant now = clock.instant();
        Map<Long, RiskLevel> before = scores.levelsOfStudent(studentId);
        int scored = 0;
        for (RiskFeatures f : features.ofStudent(studentId)) {
            if (f.isDone()) {
                scores.delete(f.assignmentId());
                continue;
            }
            RiskScore score = scorer.score(f);
            scores.save(f.assignmentId(), score, now);
            scored++;
            if (score.level() == RiskLevel.HIGH && before.get(f.assignmentId()) != RiskLevel.HIGH) {
                events.publish(new RiskBecameHigh(f.assignmentId(), studentId, score.probability(), now));
            }
        }
        return scored;
    }

    /** Students with open work whose estimate is missing or older than {@code staleBefore} (for the refresh job). */
    @Transactional(readOnly = true)
    public List<Long> studentsWithStaleRisks(Instant staleBefore) {
        return scores.studentsWithStaleScores(staleBefore);
    }

    @Transactional(readOnly = true)
    public List<StoredRisk> risksOf(Long studentId) {
        return scores.openOfStudent(studentId);
    }

    /**
     * Stored estimates plus why each open assignment is risky (up to three reasons), in one read-only transaction.
     * Reasons are computed on every read from the current {@code v_task_features}, never stored. The snapshot is
     * {@code outdated} when an open assignment has no estimate yet or an estimate {@linkplain StoredRisk#isOutdated is
     * stale}: then the probability could contradict the live reasons (e.g. LOW next to «Дедлайн уже прошёл»).
     */
    @Transactional(readOnly = true)
    public RiskSnapshot snapshotOf(Long studentId) {
        Map<Long, List<String>> reasons = new HashMap<>();
        for (RiskFeatures f : features.ofStudent(studentId)) {
            if (!f.isDone()) {
                reasons.put(f.assignmentId(), explainer.explain(f));
            }
        }
        List<StoredRisk> stored = scores.openOfStudent(studentId);
        Instant now = clock.instant();
        Set<Long> withoutEstimate = new HashSet<>(reasons.keySet());
        boolean outdated = false;
        for (StoredRisk r : stored) {
            withoutEstimate.remove(r.assignmentId());
            outdated |= r.isOutdated(now, staleAfter);
        }
        return new RiskSnapshot(stored, reasons, outdated || !withoutEstimate.isEmpty());
    }
}
