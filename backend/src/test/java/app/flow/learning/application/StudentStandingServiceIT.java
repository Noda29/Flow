package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.IntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Batch tuition totals on real PostgreSQL: one GROUP BY over payment_entries for many students. */
@IntegrationTest
@Transactional
class StudentStandingServiceIT {

    private final StudentStandingService service;
    private final JdbcClient jdbc;

    private long debtor;
    private long paidUp;
    private long overpaid;
    private long newcomer;

    @Autowired
    StudentStandingServiceIT(StudentStandingService service, JdbcClient jdbc) {
        this.service = service;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        debtor = student("debtor@flow.kg", group);
        paidUp = student("paid@flow.kg", group);
        overpaid = student("overpaid@flow.kg", group);
        newcomer = student("new@flow.kg", group);
        entry(debtor, "CHARGE", "30000.00");
        entry(debtor, "CHARGE", "5000.00");
        entry(debtor, "PAYMENT", "10000.00");
        entry(paidUp, "CHARGE", "30000.00");
        entry(paidUp, "PAYMENT", "30000.00");
        entry(overpaid, "CHARGE", "10000.00");
        entry(overpaid, "PAYMENT", "15000.00");
    }

    @Test
    void should_sumLedgerPerStudent_when_askedForGroup() {
        Map<Long, StudentStanding> standings = service.standingOf(List.of(debtor, paidUp, overpaid, newcomer));

        assertThat(standings.get(debtor).tuitionDebt()).isEqualByComparingTo("25000");
        assertThat(standings.get(paidUp).tuitionDebt()).isZero();
        assertThat(standings.get(overpaid).tuitionDebt()).isEqualByComparingTo("0.00");
        assertThat(standings.get(newcomer).tuitionDebt()).isZero();
        assertThat(standings.values())
                .allSatisfy(s -> assertThat(s.attendancePercent()).isNull());
    }

    private long student(String email, long group) {
        return id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', '%s', 'x', 'Студент', %d) returning id")
                .formatted(email, group));
    }

    private void entry(long student, String kind, String amount) {
        jdbc.sql("insert into payment_entries (student_id, kind, amount) values (:student, :kind, :amount::numeric)")
                .param("student", student)
                .param("kind", kind)
                .param("amount", amount)
                .update();
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
