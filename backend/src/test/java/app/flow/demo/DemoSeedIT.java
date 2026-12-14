package app.flow.demo;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.TestcontainersConfiguration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ActiveProfiles;

/**
 * The demo profile seeds a complete college on startup. Own profile set = own Spring context and own PostgreSQL
 * container, so the demo data never leaks into the other ITs.
 *
 * <p>The admin properties stand in for {@code FLOW_ADMIN_EMAIL} / {@code FLOW_ADMIN_PASSWORD} (the {@code test}
 * profile blanks them, and inline test properties take precedence over it).
 */
@SpringBootTest(
        properties = {
            "flow.bootstrap.admin.email=" + DemoSeedIT.ADMIN_EMAIL,
            "flow.bootstrap.admin.password=admin-password-1"
        })
@ActiveProfiles({"test", "demo"})
@Import(TestcontainersConfiguration.class)
class DemoSeedIT {

    static final String ADMIN_EMAIL = "admin@flow.local";

    private static final List<String> TABLES = List.of(
            "study_groups",
            "users",
            "subjects",
            "rooms",
            "course_offerings",
            "lessons",
            "course_materials",
            "payment_entries",
            "tasks",
            "task_assignments",
            "task_status_history",
            "notes",
            "posts",
            "post_likes",
            "follows",
            "calendar_events");

    private final DemoDataSeeder seeder;
    private final JdbcClient jdbc;

    @Autowired
    DemoSeedIT(DemoDataSeeder seeder, JdbcClient jdbc) {
        this.seeder = seeder;
        this.jdbc = jdbc;
    }

    @Test
    void should_seedDemoCollege_when_applicationStartsWithDemoProfile() {
        assertThat(count("SELECT count(*) FROM study_groups WHERE code = 'D-23-2'"))
                .isEqualTo(1);
        assertThat(count("SELECT count(*) FROM users WHERE email LIKE '%@flow.edu'"))
                .isEqualTo(7);
        assertThat(count("SELECT count(*) FROM course_offerings")).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM lessons")).isEqualTo(10);
        assertThat(count("SELECT count(*) FROM course_materials")).isEqualTo(9);
        assertThat(count("SELECT count(*) FROM payment_entries WHERE kind = 'CHARGE'"))
                .isEqualTo(8);
        assertThat(count("SELECT count(*) FROM payment_entries WHERE kind = 'PAYMENT'"))
                .isEqualTo(1);
        assertThat(count("SELECT count(*) FROM tasks")).isBetween(12L, 15L);
        assertThat(count("SELECT count(*) FROM notes")).isEqualTo(4);
        assertThat(count("SELECT count(*) FROM posts")).isEqualTo(3);
        assertThat(count("SELECT count(*) FROM calendar_events")).isEqualTo(2);
    }

    @Test
    void should_createBothDemoUsersAndAdmin_when_adminConfiguredWithDemoProfile() {
        // Issue #28: the demo seeder fills users first, the admin must still be bootstrapped.
        assertThat(count("SELECT count(*) FROM users WHERE email LIKE '%@flow.edu'"))
                .isEqualTo(7);
        assertThat(jdbc.sql("SELECT email FROM users WHERE role = 'ADMIN'")
                        .query(String.class)
                        .list())
                .containsExactly(ADMIN_EMAIL);
    }

    @Test
    void should_coverEveryTaskKindAndStatus_when_seeded() {
        assertThat(jdbc.sql("SELECT DISTINCT kind FROM tasks")
                        .query(String.class)
                        .list())
                .containsExactlyInAnyOrder("PERSONAL", "TEACHER", "GROUP");
        assertThat(jdbc.sql("SELECT DISTINCT status FROM task_assignments")
                        .query(String.class)
                        .list())
                .containsExactlyInAnyOrder("TODO", "IN_PROGRESS", "SUBMITTED", "DONE");
        assertThat(count("SELECT count(*) FROM task_assignments WHERE score IS NOT NULL"))
                .isPositive();
    }

    @Test
    void should_scoreEveryOpenAssignment_when_tasksSeeded() {
        long open = count("""
                SELECT count(*) FROM task_assignments a JOIN tasks t ON t.id = a.task_id
                WHERE a.status <> 'DONE' AND t.deadline IS NOT NULL""");

        assertThat(open).isPositive();
        assertThat(count("SELECT count(*) FROM task_risk_scores")).isEqualTo(open);
    }

    @Test
    void should_changeNothing_when_seededAgain() {
        Map<String, Long> before = snapshot();

        boolean created = seeder.seed();

        assertThat(created).isFalse();
        assertThat(snapshot()).isEqualTo(before);
    }

    private Map<String, Long> snapshot() {
        Map<String, Long> counts = new LinkedHashMap<>();
        TABLES.forEach(table -> counts.put(table, count("SELECT count(*) FROM " + table)));
        return counts;
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
