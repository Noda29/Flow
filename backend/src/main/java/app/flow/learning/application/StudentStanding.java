package app.flow.learning.application;

import java.math.BigDecimal;

/**
 * How a student stands outside of tasks, for other modules (the curator's risk radar): overall attendance in whole
 * percent ({@code null} when nothing countable is marked yet) and the tuition still owed (zero when nothing is owed).
 */
public record StudentStanding(Long studentId, Integer attendancePercent, BigDecimal tuitionDebt, String currency) {

    public StudentStanding {
        if (studentId == null || tuitionDebt == null || currency == null) {
            throw new IllegalArgumentException("studentId, tuitionDebt and currency are required");
        }
        if (attendancePercent != null && (attendancePercent < 0 || attendancePercent > 100)) {
            throw new IllegalArgumentException("attendancePercent must be 0..100, got " + attendancePercent);
        }
    }
}
