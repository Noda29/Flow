package app.flow.learning.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Totals of a student's ledger (value object). Derived from the entries on every read, so it can never drift from
 * the journal. The rule "a payment may not exceed the debt" lives here.
 */
public record PaymentBalance(BigDecimal totalCharged, BigDecimal totalPaid) {

    public static final PaymentBalance EMPTY = new PaymentBalance(BigDecimal.ZERO, BigDecimal.ZERO);

    public PaymentBalance {
        totalCharged = scaled(totalCharged);
        totalPaid = scaled(totalPaid);
    }

    /** What the student still owes; never negative. */
    public BigDecimal debt() {
        return totalCharged.subtract(totalPaid).max(BigDecimal.ZERO.setScale(2));
    }

    public String currency() {
        return PaymentEntry.CURRENCY;
    }

    /**
     * Partial payments are allowed; paying more than the debt is not (there is nothing to return the change to).
     *
     * @throws IllegalArgumentException if there is no debt or the amount exceeds it
     */
    public void requirePayable(BigDecimal amount) {
        if (debt().signum() == 0) {
            throw new IllegalArgumentException("Задолженности нет: оплачивать нечего");
        }
        if (amount.compareTo(debt()) > 0) {
            throw new IllegalArgumentException("Сумма " + amount + " больше долга " + debt() + " " + currency());
        }
    }

    /** The balance after a payment that passed {@link #requirePayable}. */
    public PaymentBalance afterPayment(BigDecimal amount) {
        return new PaymentBalance(totalCharged, totalPaid.add(amount));
    }

    private static BigDecimal scaled(BigDecimal value) {
        if (value == null || value.signum() < 0) {
            throw new IllegalArgumentException("Totals must be non-negative");
        }
        return value.setScale(2, RoundingMode.UNNECESSARY);
    }
}
