package app.flow.tasks.domain.grading;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/**
 * Strategy: how a course turns its graded works into one final result. Each course picks one; adding a new way of
 * grading means adding a class, not editing the existing ones.
 *
 * <p>The result is a percentage from 0 to 100 with two decimals, or empty when nothing is graded yet — "no grades"
 * is not the same as zero. Missing work is the caller's decision: pass it as 0 points if it should count.
 */
public interface GradingStrategy {

    Optional<BigDecimal> finalPercent(List<GradedWork> works);
}
