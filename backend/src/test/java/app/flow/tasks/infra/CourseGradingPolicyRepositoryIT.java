package app.flow.tasks.infra;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.IntegrationTest;
import app.flow.tasks.domain.grading.CourseGradingPolicy;
import app.flow.tasks.domain.grading.CourseGradingPolicyRepository;
import app.flow.tasks.domain.grading.GradingMethod;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class CourseGradingPolicyRepositoryIT {

    private final CourseGradingPolicyRepository policies;
    private final EntityManager entityManager;
    private final JdbcClient jdbc;

    private long course;

    @Autowired
    CourseGradingPolicyRepositoryIT(
            CourseGradingPolicyRepository policies, EntityManager entityManager, JdbcClient jdbc) {
        this.policies = policies;
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        long subject = id("insert into subjects (name) values ('UX-UI') returning id");
        long teacher = id("""
                insert into users (role, email, password_hash, full_name, department)
                values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id""");
        course = id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subject, teacher));
    }

    @Test
    void should_findNothing_when_courseUsesDefault() {
        assertThat(policies.findById(course)).isEmpty();
    }

    @Test
    void should_storeAndChangePolicy_when_saved() {
        policies.save(new CourseGradingPolicy(course, GradingMethod.BEST_N, 5));
        flushAndClear();

        CourseGradingPolicy stored = policies.findById(course).orElseThrow();
        assertThat(stored.getMethod()).isEqualTo(GradingMethod.BEST_N);
        assertThat(stored.getBestN()).isEqualTo(5);

        stored.change(GradingMethod.SIMPLE, null);
        policies.save(stored);
        flushAndClear();

        assertThat(policies.findById(course).orElseThrow().getMethod()).isEqualTo(GradingMethod.SIMPLE);
        assertThat(jdbc.sql("select count(*) from course_grading_policies")
                        .query(Long.class)
                        .single())
                .isEqualTo(1);
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
