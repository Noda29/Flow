package app.flow.assistant.infra;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.IntegrationTest;
import app.flow.assistant.domain.RiskFeatureSource;
import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RiskLevel;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.RiskScoreRepository;
import app.flow.assistant.domain.ScorerKind;
import app.flow.assistant.domain.StoredRisk;
import app.flow.assistant.domain.StudentRiskTotals;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** The JDBC adapters of the assistant on known data: reading v_task_features and upserting task_risk_scores. */
@IntegrationTest
@Transactional
class RiskStorageIT {

    private static final Instant SCORED_AT = Instant.parse("2026-12-11T09:00:00Z");

    private final RiskFeatureSource features;
    private final RiskScoreRepository scores;
    private final JdbcClient jdbc;

    private long anna;
    private long open;
    private long done;

    @Autowired
    RiskStorageIT(RiskFeatureSource features, RiskScoreRepository scores, JdbcClient jdbc) {
        this.features = features;
        this.scores = scores;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        anna = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'anna@flow.kg', 'x', 'Анна', %d) returning id")
                .formatted(group));
        long first = id(("insert into tasks (kind, title, author_id, deadline, created_at) values "
                        + "('PERSONAL', 'Эссе', %d, now() + interval '2 days', now() - interval '1 day') returning id")
                .formatted(anna));
        long second = id(("insert into tasks (kind, title, author_id, deadline, created_at) values "
                        + "('PERSONAL', 'Сделано', %d, now() + interval '5 days', now() - interval '1 day') returning id")
                .formatted(anna));
        open = id("insert into task_assignments (task_id, student_id) values (%d, %d) returning id"
                .formatted(first, anna));
        done = id("insert into task_assignments (task_id, student_id) values (%d, %d) returning id"
                .formatted(second, anna));
        jdbc.sql("update task_assignments set status = 'IN_PROGRESS' where id = :id")
                .param("id", done)
                .update();
        jdbc.sql("update task_assignments set status = 'DONE' where id = :id")
                .param("id", done)
                .update();
    }

    @Test
    void should_readFeaturesInContractOrder_when_loadingStudent() {
        List<RiskFeatures> found = features.ofStudent(anna);

        assertThat(found).extracting(RiskFeatures::assignmentId).containsExactly(open, done);
        RiskFeatures first = found.getFirst();
        assertThat(first.daysGiven()).isEqualTo(3.0);
        assertThat(first.hoursLeft()).isEqualTo(48.0);
        assertThat(first.isDone()).isFalse();
        assertThat(found.get(1).isDone()).isTrue();
    }

    @Test
    void should_upsertAndListOnlyOpenWork_when_savingScores() {
        scores.save(open, RiskScore.of(0.2, ScorerKind.RULE_BASED), SCORED_AT);
        scores.save(open, RiskScore.of(0.71236, ScorerKind.ONNX), SCORED_AT.plusSeconds(60));
        scores.save(done, RiskScore.of(0.9, ScorerKind.RULE_BASED), SCORED_AT);

        List<StoredRisk> risks = scores.openOfStudent(anna);

        assertThat(risks).singleElement().satisfies(r -> {
            assertThat(r.assignmentId()).isEqualTo(open);
            assertThat(r.title()).isEqualTo("Эссе");
            assertThat(r.score().probability()).isEqualTo(0.7124); // NUMERIC(5, 4)
            assertThat(r.score().level()).isEqualTo(RiskLevel.HIGH);
            assertThat(r.score().scorer()).isEqualTo(ScorerKind.ONNX);
            assertThat(r.scoredAt()).isEqualTo(SCORED_AT.plusSeconds(60));
        });
    }

    @Test
    void should_removeScore_when_deleted() {
        scores.save(open, RiskScore.of(0.5, ScorerKind.RULE_BASED), SCORED_AT);

        scores.delete(open);

        assertThat(scores.openOfStudent(anna)).isEmpty();
    }

    @Test
    void should_findStudentWithOpenWork_when_estimateMissingOrOld() {
        // The open assignment has no estimate yet; the done one never counts.
        assertThat(scores.studentsWithStaleScores(SCORED_AT)).contains(anna);

        scores.save(open, RiskScore.of(0.3, ScorerKind.RULE_BASED), SCORED_AT);

        assertThat(scores.studentsWithStaleScores(SCORED_AT)).doesNotContain(anna); // made exactly at the limit
        assertThat(scores.studentsWithStaleScores(SCORED_AT.plusSeconds(1))).contains(anna);
    }

    @Test
    void should_countHighAndTakeMaxOverOpenWork_when_totallingStudents() {
        scores.save(open, RiskScore.of(0.91, ScorerKind.ONNX), SCORED_AT);
        scores.save(done, RiskScore.of(0.99, ScorerKind.ONNX), SCORED_AT); // done work never counts

        Map<Long, StudentRiskTotals> totals = scores.totalsOfStudents(List.of(anna, -1L));

        assertThat(totals).containsOnlyKeys(anna);
        assertThat(totals.get(anna)).isEqualTo(new StudentRiskTotals(1, 0.91));
        assertThat(scores.totalsOfStudents(List.of())).isEmpty();

        // Removing the deadline from a task excludes its leftover estimate from both queries.
        jdbc.sql("update tasks set deadline = null where title = 'Эссе'").update();
        assertThat(scores.totalsOfStudents(List.of(anna))).isEmpty();
        assertThat(scores.openOfStudent(anna)).isEmpty();
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
