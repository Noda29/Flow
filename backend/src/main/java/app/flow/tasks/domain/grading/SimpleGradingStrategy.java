package app.flow.tasks.domain.grading;

import java.math.BigDecimal;
import java.util.List;

/** Every work counts the same: the mean of the percentages. Weights are ignored. */
public class SimpleGradingStrategy extends RatioGradingStrategy {

    @Override
    protected BigDecimal ratio(List<GradedWork> works) {
        return mean(works.stream().map(GradedWork::ratio).toList());
    }
}
