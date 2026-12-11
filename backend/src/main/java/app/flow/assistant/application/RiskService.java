package app.flow.assistant.application;

import app.flow.assistant.domain.RiskFeatureSource;
import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RiskScoreRepository;
import app.flow.assistant.domain.RiskScorer;
import app.flow.assistant.domain.StoredRisk;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps {@code task_risk_scores} up to date. A student's assignments are always recalculated together: a change in
 * one of them (e.g. finishing it) changes the workload feature of the others.
 */
@Service
public class RiskService {

    private final RiskFeatureSource features;
    private final RiskScoreRepository scores;
    private final RiskScorer scorer;
    private final Clock clock;

    public RiskService(RiskFeatureSource features, RiskScoreRepository scores, RiskScorer scorer, Clock clock) {
        this.features = features;
        this.scores = scores;
        this.scorer = scorer;
        this.clock = clock;
    }

    /** Scores every open assignment of the student; finished work has no risk left and loses its estimate. */
    @Transactional
    public int recalculateForStudent(Long studentId) {
        Instant now = clock.instant();
        int scored = 0;
        for (RiskFeatures f : features.ofStudent(studentId)) {
            if (f.isDone()) {
                scores.delete(f.assignmentId());
            } else {
                scores.save(f.assignmentId(), scorer.score(f), now);
                scored++;
            }
        }
        return scored;
    }

    @Transactional(readOnly = true)
    public List<StoredRisk> risksOf(Long studentId) {
        return scores.openOfStudent(studentId);
    }
}
