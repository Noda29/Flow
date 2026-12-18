package app.flow.assistant.domain;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Everything the radar knows about one student: ML risk of their open tasks, attendance and tuition debt. Turns it
 * into a {@link StudentRiskStatus} and into short human-readable factors («2 задачи с высоким риском»).
 *
 * @param highRiskTasksCount open tasks whose stored risk level is HIGH
 * @param maxRiskProbability highest stored probability over open tasks, 0 when there are none
 * @param attendancePercent overall attendance in whole percent, {@code null} when nothing is marked yet
 * @param tuitionDebt what the student still owes, zero when nothing
 */
public record StudentRiskSignals(
        int highRiskTasksCount,
        double maxRiskProbability,
        Integer attendancePercent,
        BigDecimal tuitionDebt,
        String currency) {

    public StudentRiskSignals {
        if (highRiskTasksCount < 0) {
            throw new IllegalArgumentException("highRiskTasksCount must not be negative");
        }
        if (Double.isNaN(maxRiskProbability) || maxRiskProbability < 0 || maxRiskProbability > 1) {
            throw new IllegalArgumentException("maxRiskProbability must be between 0 and 1");
        }
        if (tuitionDebt == null || tuitionDebt.signum() < 0 || currency == null) {
            throw new IllegalArgumentException("tuitionDebt must be non-negative, currency is required");
        }
    }

    public StudentRiskStatus status() {
        return StudentRiskStatus.of(this);
    }

    /** Why the student got their status, most important first; empty for a calm student. */
    public List<String> factors() {
        List<String> factors = new ArrayList<>();
        if (highRiskTasksCount > 0) {
            factors.add(RussianPlural.of(highRiskTasksCount, "задача", "задачи", "задач") + " с высоким риском");
        } else if (maxRiskProbability >= StudentRiskStatus.ATTENTION_PROBABILITY) {
            factors.add("Риск срыва дедлайна " + Math.round(maxRiskProbability * 100) + "%");
        }
        if (attendancePercent != null && attendancePercent < StudentRiskStatus.ATTENTION_ATTENDANCE) {
            factors.add("Посещаемость " + attendancePercent + "%");
        }
        if (tuitionDebt.signum() > 0) {
            factors.add("Долг " + money(tuitionDebt) + " " + currency);
        }
        return List.copyOf(factors);
    }

    /** «30 000», «1 250,5»: grouped by spaces as Russian readers expect, no trailing zeros. */
    static String money(BigDecimal amount) {
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.ROOT);
        symbols.setGroupingSeparator(' ');
        symbols.setDecimalSeparator(',');
        return new DecimalFormat("#,##0.##", symbols).format(amount);
    }
}
