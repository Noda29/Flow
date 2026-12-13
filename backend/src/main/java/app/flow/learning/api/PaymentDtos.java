package app.flow.learning.api;

import app.flow.learning.application.PaymentEntryView;
import app.flow.learning.application.PaymentLedgerView.Journal;
import app.flow.learning.application.PaymentLedgerView.Paid;
import app.flow.learning.domain.PaymentBalance;
import app.flow.learning.domain.PaymentKind;
import app.flow.shared.api.PageResponse;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * Request and response records of the payments API. Amounts are decimal numbers in KGS with at most two decimal
 * places; the domain checks the same rules again.
 */
final class PaymentDtos {

    private PaymentDtos() {}

    // --- requests -------------------------------------------------------------------------------------------------

    record PayRequest(
            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
            BigDecimal amount) {}

    /** Currency is not accepted: the ledger is KGS only. */
    record CreateChargeRequest(
            @NotNull Long studentId,

            @NotNull @DecimalMin("0.01") @Digits(integer = 10, fraction = 2)
            BigDecimal amount,

            @NotBlank @Size(max = 300) String description) {}

    // --- responses ------------------------------------------------------------------------------------------------

    record PaymentEntryResponse(
            Long id, PaymentKind kind, BigDecimal amount, String currency, String description, Instant createdAt) {
        static PaymentEntryResponse from(PaymentEntryView v) {
            return new PaymentEntryResponse(v.id(), v.kind(), v.amount(), v.currency(), v.description(), v.createdAt());
        }
    }

    /** {@code debt} = what is still to pay ("к оплате"); never negative. */
    record BalanceResponse(BigDecimal totalCharged, BigDecimal totalPaid, BigDecimal debt, String currency) {
        static BalanceResponse from(PaymentBalance b) {
            return new BalanceResponse(b.totalCharged(), b.totalPaid(), b.debt(), b.currency());
        }
    }

    /** Totals over the whole ledger plus one page of entries, newest first. */
    record MyPaymentsResponse(BalanceResponse balance, PageResponse<PaymentEntryResponse> entries) {
        static MyPaymentsResponse from(Journal journal) {
            return new MyPaymentsResponse(
                    BalanceResponse.from(journal.balance()),
                    PageResponse.from(journal.entries(), PaymentEntryResponse::from));
        }
    }

    record PayResponse(PaymentEntryResponse payment, BalanceResponse balance) {
        static PayResponse from(Paid paid) {
            return new PayResponse(PaymentEntryResponse.from(paid.payment()), BalanceResponse.from(paid.balance()));
        }
    }
}
