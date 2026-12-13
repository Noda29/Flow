package app.flow.learning.application;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.PaymentLedgerView.Journal;
import app.flow.learning.application.PaymentLedgerView.Paid;
import app.flow.learning.domain.PaymentBalance;
import app.flow.learning.domain.PaymentEntry;
import app.flow.learning.domain.PaymentLedger;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.ForbiddenException;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Tuition payments, simulated (no real acquiring): the administrator charges, the student pays from the "Оплата" tab.
 * The student is always the caller, so nobody can read or pay someone else's ledger.
 */
@Service
public class PaymentService {

    private final PaymentLedger ledger;
    private final StaffDirectory staff;
    private final Clock clock;

    public PaymentService(PaymentLedger ledger, StaffDirectory staff, Clock clock) {
        this.ledger = ledger;
        this.staff = staff;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public Journal myJournal(Long viewerId, int page, int size) {
        Long studentId = requireStudent(viewerId);
        List<PaymentEntryView> rows = ledger.findPageByStudent(studentId, page, size).stream()
                .map(PaymentEntryView::of)
                .toList();
        return new Journal(
                ledger.balanceOf(studentId), new PageResult<>(rows, page, size, ledger.countByStudent(studentId)));
    }

    /**
     * One transaction: lock the student's ledger, read the debt, check the amount, append the payment. Any exception
     * rolls everything back, so the journal never holds a payment that broke the rule. The lock makes two concurrent
     * payments run one after another: the second one sees the first one's row and is checked against the new debt.
     */
    @Transactional
    public Paid pay(Long viewerId, BigDecimal amount) {
        Long studentId = requireStudent(viewerId);
        PaymentEntry payment = PaymentEntry.payment(studentId, amount, clock.instant());

        ledger.lockStudent(studentId);
        PaymentBalance balance = ledger.balanceOf(studentId);
        balance.requirePayable(payment.getAmount());
        PaymentEntry saved = ledger.save(payment);
        return new Paid(PaymentEntryView.of(saved), balance.afterPayment(saved.getAmount()));
    }

    /** Administrator only (URL rule on /api/admin/**). 404 for an unknown user, 400 if the user is not a student. */
    @Transactional
    public PaymentEntryView charge(Long studentId, BigDecimal amount, String description) {
        staff.requireRole(studentId, Role.STUDENT, "студент");
        return PaymentEntryView.of(ledger.save(PaymentEntry.charge(studentId, amount, description, clock.instant())));
    }

    // Role from the database, not the token: the ledger belongs to students only.
    private Long requireStudent(Long viewerId) {
        UserView viewer = staff.user(viewerId);
        if (viewer.role() != Role.STUDENT) {
            throw new ForbiddenException("Оплата доступна только студенту");
        }
        return viewer.id();
    }
}
