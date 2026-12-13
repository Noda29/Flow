package app.flow.learning.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PaymentBalanceTest {

    private final PaymentBalance balance = new PaymentBalance(new BigDecimal("1000"), new BigDecimal("300"));

    @Test
    void should_computeDebt_when_partlyPaid() {
        assertThat(balance.debt()).isEqualTo(new BigDecimal("700.00"));
        assertThat(balance.currency()).isEqualTo("KGS");
    }

    @Test
    void should_haveZeroDebt_when_empty() {
        assertThat(PaymentBalance.EMPTY.debt()).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void should_allowPartialAndFullPayment_when_withinDebt() {
        assertThatCode(() -> balance.requirePayable(new BigDecimal("0.01"))).doesNotThrowAnyException();
        assertThatCode(() -> balance.requirePayable(new BigDecimal("700.00"))).doesNotThrowAnyException();
    }

    @Test
    void should_reject_when_amountExceedsDebt() {
        assertThatThrownBy(() -> balance.requirePayable(new BigDecimal("700.01")))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("больше долга 700.00");
    }

    @Test
    void should_reject_when_nothingToPay() {
        PaymentBalance settled = new PaymentBalance(new BigDecimal("500"), new BigDecimal("500"));

        assertThatThrownBy(() -> settled.requirePayable(BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Задолженности нет");
    }

    @Test
    void should_reduceDebt_when_paymentApplied() {
        PaymentBalance after = balance.afterPayment(new BigDecimal("200.00"));

        assertThat(after.totalPaid()).isEqualTo(new BigDecimal("500.00"));
        assertThat(after.debt()).isEqualTo(new BigDecimal("500.00"));
    }

    @Test
    void should_rejectNegativeTotals_when_created() {
        assertThatThrownBy(() -> new PaymentBalance(new BigDecimal("-1"), BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
