package app.flow.tasks.domain.grading;

/**
 * How a course grades; stored by name. Each method builds its own {@link GradingStrategy}, so choosing a strategy
 * never needs a {@code switch} (a new method is a new constant plus a new strategy class).
 */
public enum GradingMethod {
    /** Every graded work counts the same. */
    SIMPLE {
        @Override
        public GradingStrategy strategy(Integer bestN) {
            return new SimpleGradingStrategy();
        }
    },
    /** Works count by their weight. The default. */
    WEIGHTED {
        @Override
        public GradingStrategy strategy(Integer bestN) {
            return new WeightedGradingStrategy();
        }
    },
    /** Only the N best works count. */
    BEST_N {
        @Override
        public GradingStrategy strategy(Integer bestN) {
            if (bestN == null) {
                throw new IllegalArgumentException("bestN is required for BEST_N");
            }
            return new BestNGradingStrategy(bestN);
        }

        @Override
        public boolean needsN() {
            return true;
        }
    };

    public abstract GradingStrategy strategy(Integer bestN);

    public boolean needsN() {
        return false;
    }
}
