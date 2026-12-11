package app.flow.tasks.domain.grading;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * Only the {@code n} best works count (the weakest are dropped), each equally; e.g. "best 5 of 7 labs". With
 * {@code n} or fewer works, all of them count. Weights are ignored.
 */
public class BestNGradingStrategy extends RatioGradingStrategy {

    private final int n;

    public BestNGradingStrategy(int n) {
        if (n < 1) {
            throw new IllegalArgumentException("n must be at least 1");
        }
        this.n = n;
    }

    @Override
    protected BigDecimal ratio(List<GradedWork> works) {
        return mean(works.stream()
                .map(GradedWork::ratio)
                .sorted(Comparator.reverseOrder())
                .limit(n)
                .toList());
    }

    public int n() {
        return n;
    }
}
