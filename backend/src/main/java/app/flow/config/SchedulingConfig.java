package app.flow.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on the {@code @Scheduled} jobs (risk refresh, deadline reminders). Off with
 * {@code flow.scheduling.enabled=false}: integration tests do that, so no job writes into their data at a random
 * moment; they call the jobs directly instead.
 */
@Configuration
@EnableScheduling
@ConditionalOnBooleanProperty(name = "flow.scheduling.enabled", matchIfMissing = true)
public class SchedulingConfig {}
