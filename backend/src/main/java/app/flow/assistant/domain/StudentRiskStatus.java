package app.flow.assistant.domain;

import java.math.BigDecimal;

/**
 * How urgently a curator should look at a student. Declared from the most to the least urgent: the radar sorts by
 * this order. The rules are deliberately simple and public, so a curator can check any status by hand.
 */
public enum StudentRiskStatus {
    /** Two or more high-risk tasks, a task at 80 %+ or attendance below 60 %. */
    CRITICAL,
    /** One high-risk task, a task at 50 %+, attendance below 75 % or any tuition debt. */
    ATTENTION,
    OK;

    static final int CRITICAL_HIGH_RISK_TASKS = 2;
    static final double CRITICAL_PROBABILITY = 0.8;
    static final int CRITICAL_ATTENDANCE = 60;
    static final double ATTENTION_PROBABILITY = 0.5;
    static final int ATTENTION_ATTENDANCE = 75;

    public static StudentRiskStatus of(StudentRiskSignals s) {
        if (s.highRiskTasksCount() >= CRITICAL_HIGH_RISK_TASKS
                || s.maxRiskProbability() >= CRITICAL_PROBABILITY
                || attendanceBelow(s.attendancePercent(), CRITICAL_ATTENDANCE)) {
            return CRITICAL;
        }
        if (s.highRiskTasksCount() == 1
                || s.maxRiskProbability() >= ATTENTION_PROBABILITY
                || attendanceBelow(s.attendancePercent(), ATTENTION_ATTENDANCE)
                || s.tuitionDebt().compareTo(BigDecimal.ZERO) > 0) {
            return ATTENTION;
        }
        return OK;
    }

    /** Unknown attendance (no marks yet) is never a reason for alarm. */
    private static boolean attendanceBelow(Integer percent, int threshold) {
        return percent != null && percent < threshold;
    }
}
