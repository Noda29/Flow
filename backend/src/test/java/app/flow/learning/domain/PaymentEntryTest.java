package app.flow.learning.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PaymentEntryTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    @Test
    void should_recordChargeInKgsWithScale2_when_chargeCreated() {
        PaymentEntry charge = PaymentEntry.charge(5L, new BigDecimal("45000"), " Осенний семестр ", NOW);

        assertThat(charge.getKind()).isEqualTo(PaymentKind.CHARGE);
        assertThat(charge.getStudentId()).isEqualTo(5L);
        assertThat(charge.getAmount()).isEqualByComparingTo("45000").hasScaleOf(2);
        assertThat(charge.getCurrency()).isEqualTo("KGS");
        assertThat(charge.getDescription()).isEqualTo("Осенний семестр");
        assertThat(charge.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void should_requireDescription_when_chargeCreated() {
        assertThatThrownBy(() -> PaymentEntry.charge(5L, BigDecimal.TEN, " ", NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_useDefaultDescription_when_paymentCreated() {
        PaymentEntry payment = PaymentEntry.payment(5L, new BigDecimal("300.5"), NOW);

        assertThat(payment.getKind()).isEqualTo(PaymentKind.PAYMENT);
        assertThat(payment.getAmount()).isEqualTo(new BigDecimal("300.50"));
        assertThat(payment.getDescription()).isEqualTo("Оплата обучения");
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "0.001", "10.555", "10000000000"})
    void should_rejectAmount_when_notPositiveMoneyOrTooBig(String amount) {
        assertThatThrownBy(() -> PaymentEntry.payment(5L, new BigDecimal(amount), NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_rejectAmount_when_missing() {
        assertThatThrownBy(() -> PaymentEntry.payment(5L, null, NOW)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_acceptTrailingZeros_when_scaleAboveTwo() {
        assertThat(PaymentEntry.requireAmount(new BigDecimal("12.3400"))).isEqualTo(new BigDecimal("12.34"));
    }
}
