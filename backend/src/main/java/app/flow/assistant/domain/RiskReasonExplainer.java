package app.flow.assistant.domain;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Explains a risk estimate to the student: turns the model input ({@link RiskFeatures}, 15 features of
 * {@code v_task_features}) into at most {@link #MAX_REASONS} short Russian reasons, most important first.
 *
 * <p>Deterministic and independent of the scorer: the same features always give the same reasons, whether the ONNX
 * model or the rule-based fallback produced the probability. Only academic factors are used (no tuition debt). The
 * view fills unknown history with neutral values (attendance 1, score ratio 1, late ratio 0), so a student without
 * history gets no false reasons.
 *
 * <p>Rules are checked in {@link #RULES} order; that order is the priority. A value that is not a finite, non-negative
 * number (NaN, infinity, a negative count) never produces a reason: a broken feature must not turn into a strange
 * sentence such as «Посещаемость -20%».
 */
public class RiskReasonExplainer {

    public static final int MAX_REASONS = 3;

    static final double HOURS_IN_DAY = 24;
    static final double NOT_STARTED_WARNING_HOURS = 72;
    /** {@code status_rank} of handed-in work (SUBMITTED): the deadline is no longer the student's problem. */
    static final double SUBMITTED_RANK = 2;
    /** Whole percent: the rule compares the same number the reason shows. */
    static final long LOW_ATTENDANCE_PERCENT = 75;

    static final double FREQUENT_ABSENCES = 2;
    static final double OFTEN_LATE = 0.4;
    static final double LOW_COURSE_SCORE = 0.65;
    static final double HIGH_PARALLEL_LOAD = 3;
    static final double BUSY_SCHEDULE_LESSONS = 6;

    /** One reason: present when the features show it, empty otherwise. */
    @FunctionalInterface
    interface ReasonRule {
        Optional<String> reason(RiskFeatures f);
    }

    private static final List<ReasonRule> RULES = List.of(
            RiskReasonExplainer::deadline,
            f -> when(
                    f.statusRank() == 0 && valid(f.hoursLeft()) && f.hoursLeft() <= NOT_STARTED_WARNING_HOURS,
                    "Задача ещё не взята в работу"),
            f -> when(atLeast(f.reworkCount(), 1), "Возвращалась на доработку (" + count(f.reworkCount()) + ")"),
            RiskReasonExplainer::attendance,
            f -> when(
                    atLeast(f.recentAbsentCount(), FREQUENT_ABSENCES),
                    RussianPlural.of(count(f.recentAbsentCount()), "прогул", "прогула", "прогулов") + " за 2 недели"),
            f -> when(atLeast(f.pastLateRatio(), OFTEN_LATE), "Частые опоздания в прошлых работах"),
            f -> when(
                    valid(f.coursePastScoreRatio()) && f.coursePastScoreRatio() < LOW_COURSE_SCORE,
                    "Низкий средний балл по курсу"),
            f -> when(
                    atLeast(f.parallelLoad(), HIGH_PARALLEL_LOAD),
                    "Высокая нагрузка: ещё " + RussianPlural.of(count(f.parallelLoad()), "задача", "задачи", "задач")
                            + " рядом"),
            f -> when(
                    atLeast(f.lessonsUntilDeadline(), BUSY_SCHEDULE_LESSONS),
                    "Плотное расписание: " + RussianPlural.of(count(f.lessonsUntilDeadline()), "пара", "пары", "пар")
                            + " до дедлайна"));

    /** Up to {@link #MAX_REASONS} reasons, most important first; empty for accepted work or a calm task. */
    public List<String> explain(RiskFeatures features) {
        Objects.requireNonNull(features, "features");
        if (features.isDone()) {
            return List.of();
        }
        return RULES.stream()
                .map(rule -> rule.reason(features))
                .flatMap(Optional::stream)
                .limit(MAX_REASONS)
                .toList();
    }

    /** Only while the work is still on the student's side (TODO, IN_PROGRESS); handed-in work waits for the teacher. */
    private static Optional<String> deadline(RiskFeatures f) {
        if (!(f.statusRank() < SUBMITTED_RANK) || Double.isNaN(f.hoursLeft())) {
            return Optional.empty();
        }
        if (f.hoursLeft() < 0) {
            return Optional.of("Дедлайн уже прошёл");
        }
        return when(f.hoursLeft() < HOURS_IN_DAY, "До дедлайна менее 24 ч");
    }

    /** 0.746 is shown as 75 %, so it must not be reported as «below 75 %»: compare the rounded percent. */
    private static Optional<String> attendance(RiskFeatures f) {
        double rate = f.attendanceRate30d();
        if (!valid(rate)) {
            return Optional.empty();
        }
        long percent = percent(rate);
        return when(percent < LOW_ATTENDANCE_PERCENT, "Посещаемость " + percent + "% за 30 дней");
    }

    /** A ratio or a count the view can produce: finite and not negative. */
    private static boolean valid(double value) {
        return Double.isFinite(value) && value >= 0;
    }

    private static boolean atLeast(double value, double threshold) {
        return valid(value) && value >= threshold;
    }

    private static Optional<String> when(boolean condition, String reason) {
        return condition ? Optional.of(reason) : Optional.empty();
    }

    private static long count(double value) {
        return Math.round(value);
    }

    private static long percent(double ratio) {
        return Math.round(ratio * 100);
    }
}
