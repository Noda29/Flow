package app.flow.assistant.application;

import app.flow.assistant.domain.EarliestDeadlinePlanning;
import app.flow.assistant.domain.HighestRiskPlanning;
import app.flow.assistant.domain.PlanningStrategy;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Planning strategies are plain domain classes; registering them here makes them a {@code List} for injection. */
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
}
