package app.flow.learning.domain;

import static app.flow.shared.domain.Texts.optionalText;
import static app.flow.shared.domain.Texts.requireText;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.Objects;

/**
 * One row of a student's payment ledger: a charge by the college or a payment by the student. The ledger is
 * append-only, so an entry has no behaviour that changes it; the balance is derived from all entries
 * ({@link PaymentBalance}), never stored.
 *
 * <p>Created only through the factories {@link #charge} and {@link #payment}, which say what is being recorded.
 * Not mapped: {@code student_role} (constant from the DB default, used only by the role-checking FK).
 */
@Entity
@Table(name = "payment_entries")
public class PaymentEntry {

    /** The only currency of the ledger (CHECK in the database). */
    public static final String CURRENCY = "KGS";

    static final int DESCRIPTION_MAX_LENGTH = 300;
    static final String PAYMENT_DESCRIPTION = "Оплата обучения";
    /** NUMERIC(12, 2): at most 10 digits before the decimal point. */
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999.99");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false, length = 10)
    private PaymentKind kind;

    @Column(name = "amount", nullable = false, updatable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, updatable = false, length = 3)
    private String currency;

    @Column(name = "description", updatable = false, length = DESCRIPTION_MAX_LENGTH)
    private String description;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected PaymentEntry() {}

    private PaymentEntry(Long studentId, PaymentKind kind, BigDecimal amount, String description, Instant createdAt) {
        this.studentId = Objects.requireNonNull(studentId, "studentId must not be null");
        this.kind = kind;
        this.amount = requireAmount(amount);
        this.currency = CURRENCY;
        this.description = optionalText(description, "description", DESCRIPTION_MAX_LENGTH);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    /** The college charges the student; a charge must say what it is for. */
    public static PaymentEntry charge(Long studentId, BigDecimal amount, String description, Instant createdAt) {
        return new PaymentEntry(
                studentId,
                PaymentKind.CHARGE,
                amount,
                requireText(description, "description", DESCRIPTION_MAX_LENGTH),
                createdAt);
    }

    /** The student pays (simulated: no real acquiring). Whether the amount fits the debt is decided by the balance. */
    public static PaymentEntry payment(Long studentId, BigDecimal amount, Instant createdAt) {
        return new PaymentEntry(studentId, PaymentKind.PAYMENT, amount, PAYMENT_DESCRIPTION, createdAt);
    }

    /**
     * Positive, at most two decimal places (tyiyns), fits NUMERIC(12, 2). Returned with scale 2, so 100 and 100.0
     * are stored and compared the same way.
     */
    public static BigDecimal requireAmount(BigDecimal amount) {
        if (amount == null) {
            throw new IllegalArgumentException("Сумма обязательна");
        }
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("Сумма должна быть больше нуля");
        }
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Сумма может иметь не больше двух знаков после запятой");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new IllegalArgumentException("Сумма слишком большая");
        }
        return amount.setScale(2, RoundingMode.UNNECESSARY);
    }

    public Long getId() {
        return id;
    }

    public Long getStudentId() {
        return studentId;
    }

    public PaymentKind getKind() {
        return kind;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getDescription() {
        return description;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof PaymentEntry other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return PaymentEntry.class.hashCode();
    }

    @Override
    public String toString() {
        return "PaymentEntry{id=" + id + ", kind=" + kind + ", amount=" + amount + "}";
    }
}
