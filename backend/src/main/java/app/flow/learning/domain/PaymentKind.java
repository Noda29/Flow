package app.flow.learning.domain;

/** Row type of the payment ledger; values match the {@code payment_entries.kind} CHECK constraint. */
public enum PaymentKind {
    /** The college charges the student (tuition for a semester, a fee); increases the debt. */
    CHARGE,
    /** The student pays; decreases the debt. */
    PAYMENT
}
