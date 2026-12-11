package app.flow.analytics.domain;

import java.time.YearMonth;

/**
 * «Выполнено задач в этом месяце»: of the assignments due in the month, how many are done. {@code done} is counted
 * among the same assignments as {@code total}, so it can never exceed it (the mock-up's "17 из 5" cannot happen).
 */
public record MonthProgress(YearMonth month, int done, int total) {

    public MonthProgress {
        if (done < 0 || total < 0 || done > total) {
            throw new IllegalArgumentException("need 0 <= done <= total, got " + done + " of " + total);
        }
    }

    /** Whole percent, rounded half up; 0 when nothing is due. */
    public int percent() {
        return total == 0 ? 0 : (int) Math.round(done * 100.0 / total);
    }
}
