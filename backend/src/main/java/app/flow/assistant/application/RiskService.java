package app.flow.assistant.application;

import app.flow.assistant.domain.RiskFeatureSource;
import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RiskLevel;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.RiskScoreRepository;
import app.flow.assistant.domain.RiskScorer;
import app.flow.assistant.domain.StoredRisk;
import app.flow.assistant.domain.event.RiskBecameHigh;
import app.flow.shared.domain.DomainEventPublisher;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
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
    private final Clock clock;

    public RiskService(
            RiskFeatureSource features,
            RiskScoreRepository scores,
            RiskScorer scorer,
            DomainEventPublisher events,
            Clock clock) {
        this.features = features;
        this.scores = scores;
        this.scorer = scorer;
        this.events = events;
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
}
