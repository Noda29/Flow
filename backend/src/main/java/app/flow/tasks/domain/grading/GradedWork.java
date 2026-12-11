package app.flow.tasks.domain.grading;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.Objects;

/**
 * One graded piece of work as a grading strategy sees it (value object): points earned out of the maximum, and the
 * weight of the work in the course (used only by {@link WeightedGradingStrategy}).
 */
public record GradedWork(BigDecimal points, BigDecimal maxPoints, BigDecimal weight) {

    public GradedWork {
        Objects.requireNonNull(points, "points must not be null");
        Objects.requireNonNull(maxPoints, "maxPoints must not be null");
        Objects.requireNonNull(weight, "weight must not be null");
        if (maxPoints.signum() <= 0) {
            throw new IllegalArgumentException("maxPoints must be positive");
        }
        if (points.signum() < 0 || points.compareTo(maxPoints) > 0) {
            throw new IllegalArgumentException("points must be between 0 and maxPoints");
        }
        if (weight.signum() <= 0) {
            throw new IllegalArgumentException("weight must be positive");
        }
    }

    /** Work with weight 1. {@code double} values are converted by their decimal text, so 7.5 stays exactly 7.5. */
    public static GradedWork of(double points, double maxPoints) {
        return of(points, maxPoints, 1);
    }

    public static GradedWork of(double points, double maxPoints, double weight) {
        return new GradedWork(BigDecimal.valueOf(points), BigDecimal.valueOf(maxPoints), BigDecimal.valueOf(weight));
    }

    /** Share of the maximum, between 0 and 1. */
    public BigDecimal ratio() {
        return points.divide(maxPoints, MathContext.DECIMAL64);
    }
}
