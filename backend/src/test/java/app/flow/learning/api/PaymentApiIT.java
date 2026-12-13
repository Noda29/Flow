package app.flow.learning.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import app.flow.identity.domain.Admin;
import app.flow.identity.domain.Curator;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.Teacher;
import app.flow.identity.domain.UserRepository;
import app.flow.learning.domain.PaymentEntry;
import app.flow.learning.domain.PaymentLedger;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/** Who may use the payments API, and the JSON contract the frontend gets. Student has 1000 charged, 300 paid. */
@IntegrationTest
@Transactional
class PaymentApiIT {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final MockMvc mvc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final UserRepository users;
    private final StudyGroupRepository groups;
    private final PaymentLedger ledger;

    private long student;
    private long otherStudent;
    private long teacher;
    private long curator;
    private long admin;

    @Autowired
    PaymentApiIT(
            MockMvc mvc,
            JwtEncoder encoder,
            JwtProperties properties,
            UserRepository users,
            StudyGroupRepository groups,
            PaymentLedger ledger) {
        this.mvc = mvc;
        this.encoder = encoder;
        this.properties = properties;
        this.users = users;
        this.groups = groups;
        this.ledger = ledger;
    }

    @BeforeEach
    void seed() {
        StudyGroup group = groups.save(new StudyGroup("D-23-2", NOW));
        student = users.save(new Student("s@flow.kg", "$2a$10$x", "Студент", group.getId(), NOW))
                .getId();
        otherStudent = users.save(new Student("s2@flow.kg", "$2a$10$x", "Другой", group.getId(), NOW))
                .getId();
        teacher = users.save(new Teacher("t@flow.kg", "$2a$10$x", "Преподаватель", "ИТ", NOW))
                .getId();
        curator = users.save(new Curator("c@flow.kg", "$2a$10$x", "Куратор", null, NOW))
                .getId();
        admin = users.save(new Admin("a@flow.kg", "$2a$10$x", "Админ", NOW)).getId();

        ledger.save(PaymentEntry.charge(student, new BigDecimal("1000"), "Осенний семестр", NOW));
        ledger.save(PaymentEntry.payment(student, new BigDecimal("300"), NOW.plusSeconds(60)));
        ledger.save(PaymentEntry.charge(otherStudent, new BigDecimal("5000"), "Чужое начисление", NOW));
    }

    // --- GET /api/payments/my -----------------------------------------------------------------------------------

    @Test
    void should_returnOwnJournalAndBalance_when_student() throws Exception {
        myPayments(student, "STUDENT", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balance.totalCharged").value(1000.0))
                .andExpect(jsonPath("$.balance.totalPaid").value(300.0))
                .andExpect(jsonPath("$.balance.debt").value(700.0))
                .andExpect(jsonPath("$.balance.currency").value("KGS"))
                .andExpect(jsonPath("$.entries.page").value(0))
                .andExpect(jsonPath("$.entries.size").value(20))
                .andExpect(jsonPath("$.entries.total").value(2))
                .andExpect(jsonPath("$.entries.items[*].kind", contains("PAYMENT", "CHARGE")))
                .andExpect(jsonPath("$.entries.items[1].description").value("Осенний семестр"))
                .andExpect(jsonPath("$.entries.items[1].currency").value("KGS"))
                .andExpect(jsonPath("$.entries.items[1].createdAt").value("2026-12-11T09:00:00Z"));
    }

    @Test
    void should_paginateEntriesButKeepFullBalance_when_pageRequested() throws Exception {
        myPayments(student, "STUDENT", "?page=1&size=1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries.items", hasSize(1)))
                .andExpect(jsonPath("$.entries.items[0].kind").value("CHARGE"))
                .andExpect(jsonPath("$.balance.debt").value(700.0));
    }

    @Test
    void should_return400_when_pageSizeOutOfRange() throws Exception {
        myPayments(student, "STUDENT", "?size=0").andExpect(status().isBadRequest());
    }

    @Test
    void should_return403_when_notStudent() throws Exception {
        myPayments(teacher, "TEACHER", "").andExpect(status().isForbidden());
        myPayments(curator, "CURATOR", "").andExpect(status().isForbidden());
        myPayments(admin, "ADMIN", "").andExpect(status().isForbidden());
    }

    @Test
    void should_useRoleFromDatabase_when_tokenClaimsStudent() throws Exception {
        myPayments(teacher, "STUDENT", "").andExpect(status().isForbidden());
    }

    @Test
    void should_return401_when_noToken() throws Exception {
        mvc.perform(get("/api/payments/my")).andExpect(status().isUnauthorized());
    }

    // --- POST /api/payments/my/pay ------------------------------------------------------------------------------

    @Test
    void should_recordPaymentAndReturnNewBalance_when_studentPaysPart() throws Exception {
        pay(student, "STUDENT", "{\"amount\": 250.5}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.payment.id").isNumber())
                .andExpect(jsonPath("$.payment.kind").value("PAYMENT"))
                .andExpect(jsonPath("$.payment.amount").value(250.5))
                .andExpect(jsonPath("$.balance.totalPaid").value(550.5))
                .andExpect(jsonPath("$.balance.debt").value(449.5));

        myPayments(student, "STUDENT", "").andExpect(jsonPath("$.entries.total").value(3));
    }

    @Test
    void should_return400_when_amountExceedsDebt() throws Exception {
        pay(student, "STUDENT", "{\"amount\": 700.01}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Сумма 700.01 больше долга 700.00 KGS"));
    }

    @Test
    void should_return400WithFieldErrors_when_amountInvalid() throws Exception {
        pay(student, "STUDENT", "{\"amount\": 0}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.amount").exists());
        pay(student, "STUDENT", "{\"amount\": 10.555}").andExpect(status().isBadRequest());
        pay(student, "STUDENT", "{}").andExpect(status().isBadRequest());
    }

    @Test
    void should_return403OnPay_when_notStudent() throws Exception {
        pay(teacher, "TEACHER", "{\"amount\": 10}").andExpect(status().isForbidden());
        pay(admin, "ADMIN", "{\"amount\": 10}").andExpect(status().isForbidden());
    }

    // --- POST /api/admin/payments/charges -----------------------------------------------------------------------

    @Test
    void should_createCharge_when_admin() throws Exception {
        charge(admin, "ADMIN", chargeBody(student, "500", "Библиотечный сбор"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("CHARGE"))
                .andExpect(jsonPath("$.amount").value(500.0))
                .andExpect(jsonPath("$.currency").value("KGS"))
                .andExpect(jsonPath("$.description").value("Библиотечный сбор"));

        myPayments(student, "STUDENT", "").andExpect(jsonPath("$.balance.debt").value(1200.0));
    }

    @Test
    void should_return403OnCharge_when_notAdmin() throws Exception {
        charge(student, "STUDENT", chargeBody(student, "500", "X")).andExpect(status().isForbidden());
        charge(teacher, "TEACHER", chargeBody(student, "500", "X")).andExpect(status().isForbidden());
    }

    @Test
    void should_return400_when_chargedUserIsNotStudent() throws Exception {
        charge(admin, "ADMIN", chargeBody(teacher, "500", "X")).andExpect(status().isBadRequest());
    }

    @Test
    void should_return404_when_chargedUserUnknown() throws Exception {
        charge(admin, "ADMIN", chargeBody(Long.MAX_VALUE, "500", "X")).andExpect(status().isNotFound());
    }

    @Test
    void should_return400_when_chargeWithoutDescription() throws Exception {
        charge(admin, "ADMIN", "{\"studentId\": %d, \"amount\": 500}".formatted(student))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.description").exists());
    }

    private ResultActions myPayments(long userId, String role, String query) throws Exception {
        return mvc.perform(get("/api/payments/my" + query).header("Authorization", bearer(userId, role)));
    }

    private ResultActions pay(long userId, String role, String json) throws Exception {
        return mvc.perform(post("/api/payments/my/pay")
                .header("Authorization", bearer(userId, role))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions charge(long userId, String role, String json) throws Exception {
        return mvc.perform(post("/api/admin/payments/charges")
                .header("Authorization", bearer(userId, role))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private static String chargeBody(long studentId, String amount, String description) {
        return "{\"studentId\": %d, \"amount\": %s, \"description\": \"%s\"}".formatted(studentId, amount, description);
    }

    private String bearer(long userId, String role) {
        return TestTokens.bearer(encoder, properties, userId, role);
    }
}
