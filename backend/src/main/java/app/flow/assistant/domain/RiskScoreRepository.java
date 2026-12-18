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

    /**
     * Students who have open (not done) work with a deadline whose estimate is missing or was made before
     * {@code staleBefore}, in id order.
     */
    List<Long> studentsWithStaleScores(Instant staleBefore);

    /** Open (not done) assignments of the student that have an estimate, highest risk first. */
    List<StoredRisk> openOfStudent(Long studentId);
}
