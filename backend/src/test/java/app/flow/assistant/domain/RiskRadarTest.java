package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.Test;

class RiskRadarTest {

    private static RiskRadar.Entry student(long id, String name, int high, double max, Integer attendance) {
        return new RiskRadar.Entry(
                id,
                name,
                id + "@flow.kg",
                "D-23-2",
                new StudentRiskSignals(high, max, attendance, BigDecimal.ZERO, "KGS"));
    }

    @Test
    void should_sortByStatusThenRiskThenName_when_built() {
        RiskRadar radar = RiskRadar.of(List.of(
                student(1, "Борис", 0, 0.1, 95), // OK
                student(2, "Анна", 0, 0.6, 95), // ATTENTION 0.6
                student(3, "Ерлан", 2, 0.7, 95), // CRITICAL 0.7
                student(4, "Вера", 0, 0.9, 95), // CRITICAL 0.9
                student(5, "Айгуль", 0, 0.6, 95), // ATTENTION 0.6, name before «Анна»
                student(6, "Дана", 0, 0.0, 50))); // CRITICAL 0.0 (attendance)

        assertThat(radar.students())
                .extracting(RiskRadar.Entry::fullName)
                .containsExactly("Вера", "Ерлан", "Дана", "Айгуль", "Анна", "Борис");
        assertThat(radar.summary()).isEqualTo(new RiskRadar.Summary(6, 3, 2, 1));
    }

    @Test
    void should_beEmpty_when_noStudents() {
        RiskRadar radar = RiskRadar.of(List.of());

        assertThat(radar.students()).isEmpty();
        assertThat(radar.summary()).isEqualTo(new RiskRadar.Summary(0, 0, 0, 0));
    }
}
