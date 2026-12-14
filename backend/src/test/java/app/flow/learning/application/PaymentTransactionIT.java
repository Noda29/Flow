package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.IntegrationTest;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.UserRepository;
import app.flow.learning.application.PaymentLedgerView.Paid;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;

/**
 * The {@code @Transactional} payment against a real PostgreSQL, with real commits. Deliberately NOT a
 * {@code @Transactional} test: the service must open and commit its own transactions, and the concurrency test needs
 * two of them at once. Data is removed in {@link #cleanUp()} (deleting the user cascades to the ledger).
 *
 * <p>Starting point: the student was charged 1000.00 KGS and has paid nothing.
 */
@IntegrationTest
class PaymentTransactionIT {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final PaymentService payments;
    private final UserRepository users;
    private final StudyGroupRepository groups;
    private final JdbcClient jdbc;

    private long groupId;
    private long student;

    @Autowired
    PaymentTransactionIT(PaymentService payments, UserRepository users, StudyGroupRepository groups, JdbcClient jdbc) {
        this.payments = payments;
        this.users = users;
        this.groups = groups;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        groupId = groups.save(new StudyGroup("PAY-TX-1", NOW)).getId();
        student = users.save(new Student("pay-tx@flow.kg", "$2a$10$x", "Плательщик", groupId, NOW))
                .getId();
        payments.charge(student, new BigDecimal("1000"), "Осенний семестр");
    }

    @AfterEach
    void cleanUp() {
        jdbc.sql("delete from users where id = :id").param("id", student).update();
        jdbc.sql("delete from study_groups where id = :id").param("id", groupId).update();
    }

    @Test
    void should_commitPaymentAndRecalculateDebt_when_partialPayments() {
        Paid first = payments.pay(student, new BigDecimal("300"));
        Paid second = payments.pay(student, new BigDecimal("199.99"));

        assertThat(first.balance().debt()).isEqualByComparingTo("700");
        assertThat(second.balance().debt()).isEqualByComparingTo("500.01");
        assertThat(paymentsInDatabase()).isEqualTo(2);
        assertThat(payments.myJournal(student, 0, 20).balance().debt()).isEqualByComparingTo("500.01");
    }

    @Test
    void should_closeDebtExactly_when_payingWholeRemainder() {
        payments.pay(student, new BigDecimal("400"));

        Paid last = payments.pay(student, new BigDecimal("600.00"));

        assertThat(last.balance().debt()).isEqualByComparingTo("0");
        assertThatThrownBy(() -> payments.pay(student, new BigDecimal("0.01")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Задолженности нет");
    }

    @Test
    void should_rollBackAndKeepJournal_when_amountExceedsDebt() {
        payments.pay(student, new BigDecimal("300"));

        assertThatThrownBy(() -> payments.pay(student, new BigDecimal("700.01")))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(paymentsInDatabase()).isEqualTo(1);
        // The failed transaction released its advisory lock: the next valid payment goes through at once.
        assertThat(payments.pay(student, new BigDecimal("700")).balance().debt())
                .isEqualByComparingTo("0");
    }

    @Test
    void should_writeNothing_when_amountInvalid() {
        assertThatThrownBy(() -> payments.pay(student, new BigDecimal("0")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> payments.pay(student, new BigDecimal("-10")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> payments.pay(student, new BigDecimal("1.001")))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(paymentsInDatabase()).isZero();
    }

    @Test
    void should_acceptOnlyOne_when_twoPaymentsRaceForSameDebt() throws Exception {
        // Debt 1000, two parallel payments of 600: without the lock both would read debt 1000 and both would pass.
        CountDownLatch start = new CountDownLatch(1);
        Callable<Boolean> pay600 = () -> {
            start.await();
            try {
                payments.pay(student, new BigDecimal("600"));
                return true;
            } catch (IllegalArgumentException rejected) {
                return false;
            }
        };

        ExecutorService pool = Executors.newFixedThreadPool(2);
        List<Boolean> outcomes = new ArrayList<>();
        try {
            Future<Boolean> a = pool.submit(pay600);
            Future<Boolean> b = pool.submit(pay600);
            start.countDown();
            outcomes.add(result(a));
            outcomes.add(result(b));
        } finally {
            pool.shutdownNow();
        }

        assertThat(outcomes).containsExactlyInAnyOrder(true, false);
        assertThat(paymentsInDatabase()).isEqualTo(1);
        assertThat(payments.myJournal(student, 0, 20).balance().debt()).isEqualByComparingTo("400");
    }

    private static Boolean result(Future<Boolean> future) throws InterruptedException, ExecutionException {
        try {
            return future.get(30, TimeUnit.SECONDS);
        } catch (TimeoutException e) {
            throw new AssertionError("payment did not finish: deadlock?", e);
        }
    }

    private long paymentsInDatabase() {
        return jdbc.sql("select count(*) from payment_entries where student_id = :id and kind = 'PAYMENT'")
                .param("id", student)
                .query(Long.class)
                .single();
    }
}
