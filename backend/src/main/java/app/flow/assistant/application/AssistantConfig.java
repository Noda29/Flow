package app.flow.assistant.application;

import app.flow.assistant.domain.EarliestDeadlinePlanning;
import app.flow.assistant.domain.HighestRiskPlanning;
import app.flow.assistant.domain.PlanningStrategy;
import app.flow.assistant.domain.RiskReasonExplainer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Plain domain classes registered as beans: planning strategies (injected as a {@code List}) and the risk explainer.
 */
@Configuration
class AssistantConfig {

    @Bean
    PlanningStrategy earliestDeadlinePlanning() {
        return new EarliestDeadlinePlanning();
    }

    @Bean
    PlanningStrategy highestRiskPlanning() {
        return new HighestRiskPlanning();
    }

    @Bean
    RiskReasonExplainer riskReasonExplainer() {
        return new RiskReasonExplainer();
    }
}
