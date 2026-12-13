package app.flow.learning.application;

import app.flow.learning.domain.PaymentEntry;
import app.flow.learning.domain.PaymentKind;
import java.math.BigDecimal;
import java.time.Instant;

/** One ledger row as the "Оплата" tab shows it. */
public record PaymentEntryView(
        Long id, PaymentKind kind, BigDecimal amount, String currency, String description, Instant createdAt) {

    public static PaymentEntryView of(PaymentEntry entry) {
        return new PaymentEntryView(
                entry.getId(),
                entry.getKind(),
                entry.getAmount(),
                entry.getCurrency(),
                entry.getDescription(),
                entry.getCreatedAt());
    }
}
