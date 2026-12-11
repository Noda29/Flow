package app.flow.assistant.domain;

/** Which {@link PlanningStrategy} to use; each strategy answers for exactly one mode. */
public enum PlanningMode {
    /** Nearest deadline first. */
    EARLIEST_DEADLINE,
    /** Highest risk of missing first. */
    HIGHEST_RISK
}
