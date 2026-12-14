package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.PaymentLedgerView.Journal;
import app.flow.learning.application.PaymentLedgerView.Paid;
import app.flow.learning.domain.PaymentBalance;
import app.flow.learning.domain.PaymentEntry;
import app.flow.learning.domain.PaymentKind;
import app.flow.learning.domain.PaymentLedger;
import app.flow.shared.error.ForbiddenException;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

class PaymentServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long STUDENT = 5L;
    private static final long TEACHER = 6L;

    private final PaymentLedger ledger = mock(PaymentLedger.class);
    private final StaffDirectory staff = mock(StaffDirectory.class);
    private final PaymentService service = new PaymentService(ledger, staff, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(staff.user(STUDENT)).thenReturn(new UserView(STUDENT, "s@flow.kg", "Студент", Role.STUDENT, 7L));
        when(staff.user(TEACHER)).thenReturn(new UserView(TEACHER, "t@flow.kg", "Преподаватель", Role.TEACHER, null));
        when(ledger.save(any(PaymentEntry.class))).thenAnswer(inv -> inv.getArgument(0));
        when(ledger.balanceOf(STUDENT)).thenReturn(new PaymentBalance(new BigDecimal("1000"), new BigDecimal("300")));
    }

    @Test
    void should_returnPageAndTotals_when_studentReadsJournal() {
        when(ledger.findPageByStudent(STUDENT, 0, 20))
                .thenReturn(List.of(PaymentEntry.charge(STUDENT, new BigDecimal("1000"), "Семестр", NOW)));
        when(ledger.countByStudent(STUDENT)).thenReturn(1L);

        Journal journal = service.myJournal(STUDENT, 0, 20);

        assertThat(journal.balance().debt()).isEqualByComparingTo("700");
        assertThat(journal.entries().total()).isEqualTo(1);
        assertThat(journal.entries().items()).singleElement().satisfies(row -> {
            assertThat(row.kind()).isEqualTo(PaymentKind.CHARGE);
            assertThat(row.currency()).isEqualTo("KGS");
        });
    }

    @Test
    void should_forbidJournal_when_notStudent() {
        assertThatThrownBy(() -> service.myJournal(TEACHER, 0, 20)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void should_lockThenCheckThenSave_when_studentPaysPart() {
        Paid paid = service.pay(STUDENT, new BigDecimal("200"));

        InOrder order = inOrder(ledger);
        order.verify(ledger).lockStudent(STUDENT);
        order.verify(ledger).balanceOf(STUDENT);
        order.verify(ledger).save(any(PaymentEntry.class));
        assertThat(paid.payment().kind()).isEqualTo(PaymentKind.PAYMENT);
        assertThat(paid.payment().amount()).isEqualTo(new BigDecimal("200.00"));
        assertThat(paid.payment().createdAt()).isEqualTo(NOW);
        assertThat(paid.balance().debt()).isEqualTo(new BigDecimal("500.00"));
    }

    @Test
    void should_notSave_when_amountExceedsDebt() {
        assertThatThrownBy(() -> service.pay(STUDENT, new BigDecimal("700.01")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(ledger, never()).save(any());
    }

    @Test
    void should_notLock_when_amountInvalid() {
        assertThatThrownBy(() -> service.pay(STUDENT, new BigDecimal("-5")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(ledger, never()).lockStudent(any());
    }

    @Test
    void should_forbidPayment_when_notStudent() {
        assertThatThrownBy(() -> service.pay(TEACHER, BigDecimal.ONE)).isInstanceOf(ForbiddenException.class);
        verify(ledger, never()).save(any());
    }

    @Test
    void should_chargeStudent_when_userIsStudent() {
        when(staff.requireRole(STUDENT, Role.STUDENT, "студент"))
                .thenReturn(new UserView(STUDENT, "s@flow.kg", "Студент", Role.STUDENT, 7L));

        PaymentEntryView charge = service.charge(STUDENT, new BigDecimal("45000"), "Осенний семестр");

        assertThat(charge.kind()).isEqualTo(PaymentKind.CHARGE);
        assertThat(charge.amount()).isEqualTo(new BigDecimal("45000.00"));
        assertThat(charge.description()).isEqualTo("Осенний семестр");
    }

    @Test
    void should_notCharge_when_userIsNotStudent() {
        when(staff.requireRole(TEACHER, Role.STUDENT, "студент")).thenThrow(new IllegalArgumentException("не студент"));

        assertThatThrownBy(() -> service.charge(TEACHER, BigDecimal.TEN, "Взнос"))
                .isInstanceOf(IllegalArgumentException.class);
        verify(ledger, never()).save(any());
    }
}
