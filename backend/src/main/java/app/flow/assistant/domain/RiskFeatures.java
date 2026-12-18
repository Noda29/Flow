package app.flow.assistant.domain;

import java.util.List;

/**
 * Model input for one assignment, read from {@code v_task_features} (v2, 15 features since V22). {@link #NAMES} is the
 * Java half of the contract with the ML team: same names and ORDER as the view's feature columns and
 * {@code ml/features.json}. Changing it means changing all three and refreshing the golden file.
 */
public record RiskFeatures(
        Long assignmentId,
        double daysGiven,
        double hoursLeft,
        double statusRank,
        double hoursInStatus,
        double isGroup,
        double isGraded,
        double weight,
        double parallelLoad,
        double pastLateRatio,
        double pastScoreRatio,
        double attendanceRate30d,
        double recentAbsentCount,
        double reworkCount,
        double lessonsUntilDeadline,
        double coursePastScoreRatio) {

    public static final List<String> NAMES = List.of(
            "days_given",
            "hours_left",
            "status_rank",
            "hours_in_status",
            "is_group",
            "is_graded",
            "weight",
            "parallel_load",
            "past_late_ratio",
            "past_score_ratio",
            "attendance_rate_30d",
            "recent_absent_count",
            "rework_count",
            "lessons_until_deadline",
            "course_past_score_ratio");

    /** {@code status_rank} of accepted work (DONE). */
    public static final double DONE_RANK = 3;

    /** Decimal places kept when features are read from the database: the training data and golden file use 4. */
    public static final int SCALE = 4;

    private static final double SCALE_FACTOR = Math.pow(10, SCALE);

    /** Values in {@link #NAMES} order, as the model expects them. */
    public float[] toArray() {
        double[] values = values();
        float[] result = new float[values.length];
        for (int i = 0; i < values.length; i++) {
            result[i] = (float) values[i];
        }
        return result;
    }

    /** Builds features from values in {@link #NAMES} order (the way the database and golden files store them). */
    public static RiskFeatures of(Long assignmentId, double[] values) {
        if (values.length != NAMES.size()) {
            throw new IllegalArgumentException("expected " + NAMES.size() + " features, got " + values.length);
        }
        return new RiskFeatures(
                assignmentId,
                values[0],
                values[1],
                values[2],
                values[3],
                values[4],
                values[5],
                values[6],
                values[7],
                values[8],
                values[9],
                values[10],
                values[11],
                values[12],
                values[13],
                values[14]);
    }

    /**
     * Like {@link #of}, but every value is rounded to {@link #SCALE} decimals first, so a row read from
     * {@code v_task_features} reaches the model exactly as the training data and golden cases look (tree models split
     * on thresholds, and an unrounded hours value can fall on the other side of one).
     */
    public static RiskFeatures ofRounded(Long assignmentId, double[] values) {
        double[] rounded = new double[values.length];
        for (int i = 0; i < values.length; i++) {
            rounded[i] = round(values[i]);
        }
        return of(assignmentId, rounded);
    }

    static double round(double value) {
        return Math.round(value * SCALE_FACTOR) / SCALE_FACTOR;
    }

    public boolean isDone() {
        return statusRank >= DONE_RANK;
    }

    private double[] values() {
        return new double[] {
            daysGiven,
            hoursLeft,
            statusRank,
            hoursInStatus,
            isGroup,
            isGraded,
            weight,
            parallelLoad,
            pastLateRatio,
            pastScoreRatio,
            attendanceRate30d,
            recentAbsentCount,
            reworkCount,
            lessonsUntilDeadline,
            coursePastScoreRatio
        };
    }
}
