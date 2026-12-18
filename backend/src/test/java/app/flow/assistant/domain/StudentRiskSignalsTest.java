package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class StudentRiskSignalsTest {

    @Test
    void should_listAllFactors_when_everythingIsWrong() {
        StudentRiskSignals s = new StudentRiskSignals(2, 0.91, 62, new BigDecimal("30000.00"), "KGS");

        assertThat(s.factors()).containsExactly("2 задачи с высоким риском", "Посещаемость 62%", "Долг 30 000 KGS");
    }

    @Test
    void should_mentionProbability_when_noHighRiskTaskButNoticeableRisk() {
        StudentRiskSignals s = new StudentRiskSignals(0, 0.555, null, BigDecimal.ZERO, "KGS");

        assertThat(s.factors()).containsExactly("Риск срыва дедлайна 56%");
    }

    @Test
    void should_useSingularForm_when_oneHighRiskTask() {
        StudentRiskSignals s = new StudentRiskSignals(1, 0.7, 100, BigDecimal.ZERO, "KGS");

        assertThat(s.factors()).containsExactly("1 задача с высоким риском");
    }

    @Test
    void should_haveNoFactors_when_studentIsCalm() {
        assertThat(new StudentRiskSignals(0, 0.2, 95, BigDecimal.ZERO, "KGS").factors())
                .isEmpty();
    }

    @Test
    void should_formatMoneyWithSpaces_when_debtHasKopecks() {
        assertThat(StudentRiskSignals.money(new BigDecimal("1250.50"))).isEqualTo("1 250,5");
        assertThat(StudentRiskSignals.money(new BigDecimal("1234567.00"))).isEqualTo("1 234 567");
    }

    @Test
    void should_reject_when_valuesOutOfRange() {
        assertThatThrownBy(() -> new StudentRiskSignals(-1, 0, null, BigDecimal.ZERO, "KGS"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new StudentRiskSignals(0, 1.2, null, BigDecimal.ZERO, "KGS"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new StudentRiskSignals(0, 0, null, new BigDecimal("-1"), "KGS"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
