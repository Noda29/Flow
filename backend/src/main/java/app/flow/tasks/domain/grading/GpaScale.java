package app.flow.tasks.domain.grading;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Objects;
import java.util.Optional;

/**
 * Strategy: how a college turns a course's final percent into grade points, and the grade point average (GPA) of a
 * student over their courses. Colleges use different scales; a new one is a new class, the rest of the code does not
 * change.
 */
public interface GpaScale {

    /** The top of the scale, e.g. 4.0. */
    BigDecimal maxPoints();

    /** Grade points of one course for its final percent (0–100). */
    BigDecimal pointsFor(BigDecimal finalPercent);

    /**
     * The average of the points of the given final percents, two decimals (half up), or empty when no course has a
     * final result yet: "no GPA" is not the same as 0.
     */
    default Optional<BigDecimal> average(Collection<BigDecimal> finalPercents) {
        Objects.requireNonNull(finalPercents, "finalPercents must not be null");
        if (finalPercents.isEmpty()) {
            return Optional.empty();
        }
        BigDecimal sum = finalPercents.stream().map(this::pointsFor).reduce(BigDecimal.ZERO, BigDecimal::add);
        return Optional.of(sum.divide(BigDecimal.valueOf(finalPercents.size()), 2, RoundingMode.HALF_UP));
    }
}
