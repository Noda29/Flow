package app.flow.tasks.domain.grading;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * The common 4.0 scale by letter grade: A (90–100) = 4, B (80–89) = 3, C (70–79) = 2, D (60–69) = 1, F (below 60) = 0.
 * The bounds are inclusive from below, so 89.99 is still a B.
 */
public class FourPointGpaScale implements GpaScale {

    private static final BigDecimal MAX = new BigDecimal("4.0");
    private static final int[] LOWER_BOUNDS = {90, 80, 70, 60};

    @Override
    public BigDecimal maxPoints() {
        return MAX;
    }

    @Override
    public BigDecimal pointsFor(BigDecimal finalPercent) {
        Objects.requireNonNull(finalPercent, "finalPercent must not be null");
        if (finalPercent.signum() < 0 || finalPercent.compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("finalPercent must be between 0 and 100");
        }
        for (int i = 0; i < LOWER_BOUNDS.length; i++) {
            if (finalPercent.compareTo(BigDecimal.valueOf(LOWER_BOUNDS[i])) >= 0) {
                return BigDecimal.valueOf(LOWER_BOUNDS.length - i);
            }
        }
        return BigDecimal.ZERO;
    }
}
