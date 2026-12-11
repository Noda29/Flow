package app.flow.assistant.application;

import app.flow.assistant.domain.RiskFeatures;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.RiskScorer;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Decorator: asks the primary scorer (the ONNX model) and falls back to the rules when the model is missing or
 * inference fails, so the assistant never stops working because of the model. The stored {@code scorer} column shows
 * which one answered.
 */
public class FallbackRiskScorer implements RiskScorer {

    private static final Logger log = LoggerFactory.getLogger(FallbackRiskScorer.class);

    private final RiskScorer primary;
    private final RiskScorer fallback;

    public FallbackRiskScorer(RiskScorer primary, RiskScorer fallback) {
        this.primary = Objects.requireNonNull(primary, "primary must not be null");
        this.fallback = Objects.requireNonNull(fallback, "fallback must not be null");
    }

    @Override
    public RiskScore score(RiskFeatures features) {
        if (!primary.isAvailable()) {
            return fallback.score(features);
        }
        try {
            return primary.score(features);
        } catch (RuntimeException ex) {
            log.warn("Primary risk scorer failed for assignment {}, using the fallback", features.assignmentId(), ex);
            return fallback.score(features);
        }
    }
}
