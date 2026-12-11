package app.flow.tasks.domain;

import app.flow.tasks.domain.grading.GradedWork;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.time.Instant;

/**
 * What teacher and group tasks have in common: a teacher sets them within a course, reviews the work and may grade it
 * ({@code maxScore}; {@code null} = checked but not graded). {@code weight} is used by the weighted grading strategy.
 */
@Entity
public abstract class ReviewedTask extends Task {

    /** Largest value of a {@code NUMERIC(6, 2)} column. */
    static final BigDecimal MAX_VALUE = new BigDecimal("9999.99");

    static final BigDecimal DEFAULT_WEIGHT = BigDecimal.ONE;

    @Column(name = "max_score", precision = 6, scale = 2)
    private BigDecimal maxScore;

    @Column(name = "weight", precision = 6, scale = 2)
    private BigDecimal weight;

    /** For Hibernate only. */
    protected ReviewedTask() {}

    /** {@code maxScore} may be {@code null} (not graded); {@code weight} {@code null} means the default 1. */
    protected ReviewedTask(
            String title,
            String description,
            Long teacherId,
            Long courseOfferingId,
            Instant deadline,
            BigDecimal maxScore,
            BigDecimal weight,
            Instant createdAt) {
        super(title, description, teacherId, courseOfferingId, deadline, createdAt);
        this.maxScore = maxScore == null ? null : requirePositive(maxScore, "maxScore");
        this.weight = weight == null ? DEFAULT_WEIGHT : requirePositive(weight, "weight");
    }

    @Override
    public boolean requiresReview() {
        return true;
    }

    @Override
    public boolean belongsToCourse() {
        return true;
    }

    @Override
    public boolean isGraded() {
        return maxScore != null;
    }

    @Override
    void requireValidScore(BigDecimal score) {
        if (!isGraded()) {
            throw new IllegalArgumentException("this task is not graded");
        }
        requireNumeric(score, "score");
        if (score.signum() < 0 || score.compareTo(maxScore) > 0) {
            throw new IllegalArgumentException("score must be between 0 and " + maxScore.toPlainString());
        }
    }

    @Override
    GradedWork toGradedWork(BigDecimal score) {
        return new GradedWork(score, maxScore, weight);
    }

    @Override
    public BigDecimal getMaxScore() {
        return maxScore;
    }

    public BigDecimal getWeight() {
        return weight;
    }

    private static BigDecimal requirePositive(BigDecimal value, String field) {
        requireNumeric(value, field);
        if (value.signum() <= 0) {
            throw new IllegalArgumentException(field + " must be positive");
        }
        return value;
    }

    // Fits NUMERIC(6, 2): PostgreSQL would silently round a third decimal, so it is rejected instead.
    private static void requireNumeric(BigDecimal value, String field) {
        if (value == null) {
            throw new IllegalArgumentException(field + " must not be null");
        }
        if (value.stripTrailingZeros().scale() > 2 || value.abs().compareTo(MAX_VALUE) > 0) {
            throw new IllegalArgumentException(field + " must have at most 2 decimals and be at most " + MAX_VALUE);
        }
    }
}
