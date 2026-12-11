package app.flow.assistant.domain;

/** Risk of missing the deadline, as shown to the student. */
public enum RiskLevel {
    LOW,
    MEDIUM,
    HIGH;

    static final double MEDIUM_FROM = 0.35;
    static final double HIGH_FROM = 0.65;

    public static RiskLevel of(double probability) {
        if (probability >= HIGH_FROM) {
            return HIGH;
        }
        return probability >= MEDIUM_FROM ? MEDIUM : LOW;
    }
}
