package app.flow.assistant.domain;

/** Probability of missing the deadline (0..1), its level and the scorer that computed it. */
public record RiskScore(double probability, RiskLevel level, ScorerKind scorer) {

    public RiskScore {
        if (Double.isNaN(probability) || probability < 0 || probability > 1) {
            throw new IllegalArgumentException("probability must be between 0 and 1, got " + probability);
        }
        if (level == null || scorer == null) {
            throw new IllegalArgumentException("level and scorer are required");
        }
    }

    public static RiskScore of(double probability, ScorerKind scorer) {
        return new RiskScore(probability, RiskLevel.of(probability), scorer);
    }
}
