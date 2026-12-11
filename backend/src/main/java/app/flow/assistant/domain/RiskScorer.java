package app.flow.assistant.domain;

/**
 * Strategy: estimates the risk that an assignment misses its deadline. Implementations: {@link RuleBasedRiskScorer}
 * (always available) and the ONNX model (in infra), combined by the {@code FallbackRiskScorer} decorator.
 */
public interface RiskScorer {

    RiskScore score(RiskFeatures features);

    /** {@code false} when the scorer cannot work at all (e.g. the model file is missing). */
    default boolean isAvailable() {
        return true;
    }
}
