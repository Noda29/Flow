package app.flow.assistant.infra;

import app.flow.assistant.application.FallbackRiskScorer;
import app.flow.assistant.domain.RiskScorer;
import app.flow.assistant.domain.RuleBasedRiskScorer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.io.ResourceLoader;

/**
 * Wires the risk scorers: the ONNX model when its file is present, decorated with the rule-based fallback. Code that
 * needs a {@link RiskScorer} gets the decorated one ({@link Primary}).
 */
@Configuration
class RiskScorerConfig {

    @Bean(destroyMethod = "close")
    OnnxRiskScorer onnxRiskScorer(
            ResourceLoader resources,
            @Value("${flow.risk.model-location}") String modelLocation,
            @Value("${flow.risk.probability-output}") String probabilityOutput) {
        return OnnxRiskScorer.load(resources.getResource(modelLocation), probabilityOutput);
    }

    @Bean
    @Primary
    RiskScorer riskScorer(OnnxRiskScorer onnx) {
        return new FallbackRiskScorer(onnx, new RuleBasedRiskScorer());
    }
}
