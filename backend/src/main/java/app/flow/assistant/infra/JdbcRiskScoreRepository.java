package app.flow.assistant.infra;

import app.flow.assistant.domain.RiskLevel;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.RiskScoreRepository;
import app.flow.assistant.domain.ScorerKind;
import app.flow.assistant.domain.StoredRisk;
import app.flow.assistant.domain.StudentRiskTotals;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/** {@code task_risk_scores} through plain SQL: one upsert per assignment, no entity needed. */
@Repository
class JdbcRiskScoreRepository implements RiskScoreRepository {

    private final JdbcClient jdbc;

    JdbcRiskScoreRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void save(Long assignmentId, RiskScore score, Instant scoredAt) {
        jdbc.sql("""
                        INSERT INTO task_risk_scores (assignment_id, probability, level, scorer, scored_at)
                        VALUES (:assignmentId, :probability, :level, :scorer, :scoredAt)
                        ON CONFLICT (assignment_id) DO UPDATE
                            SET probability = excluded.probability,
                                level       = excluded.level,
                                scorer      = excluded.scorer,
                                scored_at   = excluded.scored_at
                        """)
                .param("assignmentId", assignmentId)
                // NUMERIC(5, 4): store with four decimals.
                .param("probability", BigDecimal.valueOf(score.probability()).setScale(4, RoundingMode.HALF_UP))
                .param("level", score.level().name())
                .param("scorer", score.scorer().name())
                .param("scoredAt", Timestamp.from(scoredAt))
                .update();
    }

    @Override
    public void delete(Long assignmentId) {
        jdbc.sql("DELETE FROM task_risk_scores WHERE assignment_id = :id")
                .param("id", assignmentId)
                .update();
    }

    @Override
    public Map<Long, RiskLevel> levelsOfStudent(Long studentId) {
        Map<Long, RiskLevel> levels = new HashMap<>();
        jdbc.sql("""
                        SELECT r.assignment_id, r.level FROM task_risk_scores r
                        JOIN task_assignments a ON a.id = r.assignment_id
                        WHERE a.student_id = :studentId
                        """).param("studentId", studentId).query(rs -> {
            levels.put(rs.getLong("assignment_id"), RiskLevel.valueOf(rs.getString("level")));
        });
        return levels;
    }

    @Override
    public List<Long> studentsWithStaleScores(Instant staleBefore) {
        return jdbc.sql("""
                        SELECT DISTINCT a.student_id
                        FROM task_assignments a
                                 JOIN tasks t ON t.id = a.task_id
                                 LEFT JOIN task_risk_scores r ON r.assignment_id = a.id
                        WHERE a.status <> 'DONE'
                          AND t.deadline IS NOT NULL
                          AND (r.scored_at IS NULL OR r.scored_at < :staleBefore)
                        ORDER BY a.student_id
                        """)
                .param("staleBefore", Timestamp.from(staleBefore))
                .query(Long.class)
                .list();
    }

    @Override
    public List<StoredRisk> openOfStudent(Long studentId) {
        return jdbc.sql("""
                        SELECT r.assignment_id, t.id AS task_id, t.title, t.deadline,
                               r.probability, r.level, r.scorer, r.scored_at
                        FROM task_risk_scores r
                                 JOIN task_assignments a ON a.id = r.assignment_id
                                 JOIN tasks t ON t.id = a.task_id
                        WHERE a.student_id = :studentId
                          AND a.status <> 'DONE'
                          AND t.deadline IS NOT NULL
                        ORDER BY r.probability DESC, t.deadline, r.assignment_id
                        """)
                .param("studentId", studentId)
                .query((rs, n) -> new StoredRisk(
                        rs.getLong("assignment_id"),
                        rs.getLong("task_id"),
                        rs.getString("title"),
                        rs.getTimestamp("deadline").toInstant(),
                        new RiskScore(
                                rs.getBigDecimal("probability").doubleValue(),
                                RiskLevel.valueOf(rs.getString("level")),
                                ScorerKind.valueOf(rs.getString("scorer"))),
                        rs.getTimestamp("scored_at").toInstant()))
                .list();
    }

    @Override
    public Map<Long, StudentRiskTotals> totalsOfStudents(Collection<Long> studentIds) {
        Map<Long, StudentRiskTotals> totals = new HashMap<>();
        if (studentIds.isEmpty()) {
            return totals;
        }
        jdbc.sql("""
                        SELECT a.student_id,
                               count(*) FILTER (WHERE r.level = 'HIGH') AS high_risk_tasks,
                               max(r.probability)                       AS max_probability
                        FROM task_risk_scores r
                                 JOIN task_assignments a ON a.id = r.assignment_id
                                 JOIN tasks t ON t.id = a.task_id
                        WHERE a.student_id IN (:studentIds)
                          AND a.status <> 'DONE'
                          AND t.deadline IS NOT NULL
                        GROUP BY a.student_id
                        """).param("studentIds", studentIds).query(rs -> {
            totals.put(
                    rs.getLong("student_id"),
                    new StudentRiskTotals(
                            rs.getInt("high_risk_tasks"),
                            rs.getBigDecimal("max_probability").doubleValue()));
        });
        return totals;
    }
}
