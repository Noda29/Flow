package app.flow.assistant.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/**
 * «Радар рисков» over HTTP on known data: role matrix, isolation of another curator's group, the order of students and
 * the summary. Risk estimates are inserted directly, as the recalculation would store them.
 */
@IntegrationTest
@Transactional
class RiskRadarApiIT {

    private static final String RADAR = "/api/assistant/curator/risk-radar";

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long curatorA;
    private long curatorB;
    private long admin;
    private long teacher;
    private long groupB;
    private long beka;

    @Autowired
    RiskRadarApiIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        curatorA = staff("CURATOR", "curator.a@flow.kg");
        curatorB = staff("CURATOR", "curator.b@flow.kg");
        admin = staff("ADMIN", "admin@flow.kg");
        teacher = id("insert into users (role, email, password_hash, full_name, department) "
                + "values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id");
        long groupA = id(
                "insert into study_groups (code, curator_id) values ('D-23-2', %d) returning id".formatted(curatorA));
        groupB = id(
                "insert into study_groups (code, curator_id) values ('D-23-3', %d) returning id".formatted(curatorB));

        // Group A: two CRITICAL (by max risk and by two HIGH tasks), one ATTENTION (debt), one OK.
        long dana = student("Дана", "dana@flow.kg", groupA);
        risk(dana, "0.9000", "HIGH");
        beka = student("Бека", "beka@flow.kg", groupA);
        risk(beka, "0.7000", "HIGH");
        risk(beka, "0.7500", "HIGH");
        long anna = student("Анна", "anna@flow.kg", groupA);
        jdbc.sql("insert into payment_entries (student_id, kind, amount) values (:id, 'CHARGE', 30000)")
                .param("id", anna)
                .update();
        long vika = student("Вика", "vika@flow.kg", groupA);
        risk(vika, "0.2000", "LOW");

        // Group B belongs to another curator.
        long erlan = student("Ерлан", "erlan@flow.kg", groupB);
        risk(erlan, "0.8500", "HIGH");
    }

    @Test
    void should_showOwnGroupsSorted_when_curatorAsks() throws Exception {
        as(curatorA, get(RADAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalStudents").value(4))
                .andExpect(jsonPath("$.summary.criticalCount").value(2))
                .andExpect(jsonPath("$.summary.attentionCount").value(1))
                .andExpect(jsonPath("$.summary.okCount").value(1))
                .andExpect(jsonPath("$.students[*].fullName", contains("Дана", "Бека", "Анна", "Вика")))
                .andExpect(jsonPath("$.students[*].riskStatus", contains("CRITICAL", "CRITICAL", "ATTENTION", "OK")))
                .andExpect(jsonPath("$.students[1].studentId").value(beka))
                .andExpect(jsonPath("$.students[1].email").value("beka@flow.kg"))
                .andExpect(jsonPath("$.students[1].groupCode").value("D-23-2"))
                .andExpect(jsonPath("$.students[1].highRiskTasksCount").value(2))
                .andExpect(jsonPath("$.students[1].maxRiskProbability").value(0.75))
                .andExpect(jsonPath("$.students[1].factors", contains("2 задачи с высоким риском")))
                .andExpect(jsonPath("$.students[2].tuitionDebt").value(30000))
                .andExpect(jsonPath("$.students[2].currency").value("KGS"))
                .andExpect(jsonPath("$.students[2].attendancePercent").value(nullValue()))
                .andExpect(jsonPath("$.students[2].factors", contains("Долг 30 000 KGS")))
                .andExpect(jsonPath("$.students[3].factors", hasSize(0)));
    }

    @Test
    void should_return403_when_curatorAsksForAnotherCuratorsOrUnknownGroup() throws Exception {
        as(curatorA, get(RADAR).param("groupId", String.valueOf(groupB))).andExpect(status().isForbidden());
        as(curatorA, get(RADAR).param("groupId", "999999")).andExpect(status().isForbidden());

        as(curatorB, get(RADAR).param("groupId", String.valueOf(groupB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[*].fullName", contains("Ерлан")));
    }

    @Test
    void should_returnEmptyRadar_when_curatorHasNoGroupsOrGroupIsEmpty() throws Exception {
        long curatorWithoutGroups = staff("CURATOR", "curator.empty@flow.kg");
        as(curatorWithoutGroups, get(RADAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalStudents").value(0))
                .andExpect(jsonPath("$.students", hasSize(0)));

        long emptyGroup = id("insert into study_groups (code, curator_id) values ('D-24-0', %d) returning id"
                .formatted(curatorWithoutGroups));
        as(curatorWithoutGroups, get(RADAR).param("groupId", String.valueOf(emptyGroup)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalStudents").value(0))
                .andExpect(jsonPath("$.students", hasSize(0)));
    }

    @Test
    void should_showAllOrOneGroup_when_adminAsks() throws Exception {
        as(admin, get(RADAR))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summary.totalStudents").value(5))
                .andExpect(jsonPath("$.students[0].fullName").value("Дана"))
                .andExpect(jsonPath("$.students[1].fullName").value("Ерлан"));

        as(admin, get(RADAR).param("groupId", String.valueOf(groupB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students", hasSize(1)));

        as(admin, get(RADAR).param("groupId", "999999")).andExpect(status().isNotFound());
    }

    @Test
    void should_return403_when_studentOrTeacherAsks() throws Exception {
        as(beka, get(RADAR)).andExpect(status().isForbidden());
        as(teacher, get(RADAR)).andExpect(status().isForbidden());
    }

    @Test
    void should_return401_when_noToken() throws Exception {
        mvc.perform(get(RADAR)).andExpect(status().isUnauthorized());
    }

    private long staff(String role, String email) {
        return id("insert into users (role, email, password_hash, full_name) values ('%s', '%s', 'x', 'Сотрудник') "
                        .formatted(role, email)
                + "returning id");
    }

    private long student(String name, String email, long group) {
        return id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', '%s', 'x', '%s', %d) returning id")
                .formatted(email, name, group));
    }

    /** An open personal task of the student with a stored estimate. */
    private void risk(long student, String probability, String level) {
        long task = id(("insert into tasks (kind, title, author_id, deadline, created_at) values "
                        + "('PERSONAL', 'Задача', %d, now() + interval '2 days', now() - interval '1 day') returning id")
                .formatted(student));
        long assignment = id("insert into task_assignments (task_id, student_id) values (%d, %d) returning id"
                .formatted(task, student));
        jdbc.sql("""
                        insert into task_risk_scores (assignment_id, probability, level, scorer, scored_at)
                        values (:assignment, :probability::numeric, :level, 'ONNX', now())
                        """)
                .param("assignment", assignment)
                .param("probability", probability)
                .param("level", level)
                .update();
    }

    private ResultActions as(long userId, MockHttpServletRequestBuilder request) throws Exception {
        String role = jdbc.sql("select role from users where id = :id")
                .param("id", userId)
                .query(String.class)
                .single();
        request.header("Authorization", TestTokens.bearer(encoder, properties, userId, role));
        return mvc.perform(request);
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
