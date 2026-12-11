package app.flow.tasks.domain.grading;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Template Method for the strategies: input checks, the empty case and the final rounding are written once here;
 * a subclass only says how a non-empty list of works becomes one ratio between 0 and 1.
 */
public abstract class RatioGradingStrategy implements GradingStrategy {

    static final int SCALE = 2;
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    @Override
    public final Optional<BigDecimal> finalPercent(List<GradedWork> works) {
        Objects.requireNonNull(works, "works must not be null");
        if (works.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("works must not contain null");
        }
        if (works.isEmpty()) {
            return Optional.empty();
        }
        return Optional.of(ratio(works).multiply(HUNDRED).setScale(SCALE, RoundingMode.HALF_UP));
    }

    /** Overall ratio for a non-empty list, unrounded. */
    protected abstract BigDecimal ratio(List<GradedWork> works);

    protected static BigDecimal mean(List<BigDecimal> ratios) {
        BigDecimal sum = ratios.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return sum.divide(BigDecimal.valueOf(ratios.size()), MathContext.DECIMAL64);
    }
}
