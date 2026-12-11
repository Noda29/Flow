package app.flow.tasks.domain.grading;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

/**
 * Works count by their weight, e.g. exam 40, labs 20 each: {@code Σ(ratio × weight) / Σ weight}. Weights are
 * relative and need not add up to 100.
 */
public class WeightedGradingStrategy extends RatioGradingStrategy {

    @Override
    protected BigDecimal ratio(List<GradedWork> works) {
        BigDecimal weighted = BigDecimal.ZERO;
        BigDecimal totalWeight = BigDecimal.ZERO;
        for (GradedWork work : works) {
            weighted = weighted.add(work.ratio().multiply(work.weight()));
            totalWeight = totalWeight.add(work.weight());
        }
        return weighted.divide(totalWeight, MathContext.DECIMAL64);
    }
}
