package app.flow.assistant.domain;

import java.util.List;

/**
 * Model input for one assignment, read from {@code v_task_features}. {@link #NAMES} is the Java half of the
 * contract with the ML team: same names and ORDER as the view's feature columns and {@code ml/features.json}.
 * Changing it means changing all three and refreshing the golden file.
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
        double pastScoreRatio) {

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
            "past_score_ratio");

    /** {@code status_rank} of accepted work (DONE). */
    public static final double DONE_RANK = 3;

    /** Values in {@link #NAMES} order, as the model expects them. */
    public float[] toArray() {
        return new float[] {
            (float) daysGiven,
            (float) hoursLeft,
            (float) statusRank,
            (float) hoursInStatus,
            (float) isGroup,
            (float) isGraded,
            (float) weight,
            (float) parallelLoad,
            (float) pastLateRatio,
            (float) pastScoreRatio
        };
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
                values[9]);
    }

    public boolean isDone() {
        return statusRank >= DONE_RANK;
    }
}
