package app.flow.assistant.domain;

import java.time.Instant;
import java.util.List;
import java.util.Map;

/** Port for {@code task_risk_scores}: the last estimate per assignment. */
public interface RiskScoreRepository {

    /** Inserts or replaces the estimate of the assignment. */
    void save(Long assignmentId, RiskScore score, Instant scoredAt);

    void delete(Long assignmentId);

    /** Currently stored level per assignment of the student (assignments without an estimate are absent). */
    Map<Long, RiskLevel> levelsOfStudent(Long studentId);

    /** Open (not done) assignments of the student that have an estimate, highest risk first. */
    List<StoredRisk> openOfStudent(Long studentId);
}
