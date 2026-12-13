package app.flow.learning.application;

import app.flow.learning.domain.PaymentBalance;
import app.flow.shared.application.PageResult;

/**
 * Results of the payment use cases: the student's journal with the totals over all entries (not only this page), and
 * the outcome of one payment.
 */
public final class PaymentLedgerView {

    private PaymentLedgerView() {}

    public record Journal(PaymentBalance balance, PageResult<PaymentEntryView> entries) {}

    public record Paid(PaymentEntryView payment, PaymentBalance balance) {}
}
