package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class StudentRiskStatusTest {

    private static StudentRiskSignals signals(int high, double max, Integer attendance, String debt) {
        return new StudentRiskSignals(high, max, attendance, new BigDecimal(debt), "KGS");
    }

    @ParameterizedTest(name = "high={0}, max={1}, attendance={2}, debt={3} -> {4}")
    @CsvSource(
            nullValues = "null",
            value = {
                // CRITICAL: each rule alone, right on the boundary.
                "2, 0.70, 90,   0,     CRITICAL",
                "0, 0.80, 90,   0,     CRITICAL",
                "0, 0.00, 59,   0,     CRITICAL",
                // ATTENTION: each rule alone, right on the boundary.
                "1, 0.65, 90,   0,     ATTENTION",
                "0, 0.50, 90,   0,     ATTENTION",
                "0, 0.79, 90,   0,     ATTENTION",
                "0, 0.00, 60,   0,     ATTENTION",
                "0, 0.00, 74,   0,     ATTENTION",
                "0, 0.00, 90,   0.01,  ATTENTION",
                // OK: just below every threshold; unknown attendance is not alarming.
                "0, 0.49, 75,   0,     OK",
                "0, 0.10, null, 0,     OK",
                // CRITICAL wins over ATTENTION reasons.
                "1, 0.90, 70,   30000, CRITICAL",
            })
    void should_classifyStudent_when_signalsGiven(
            int high, double max, Integer attendance, String debt, StudentRiskStatus expected) {
        assertThat(signals(high, max, attendance, debt).status()).isEqualTo(expected);
    }
}
