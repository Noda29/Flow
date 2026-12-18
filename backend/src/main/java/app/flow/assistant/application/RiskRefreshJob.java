package app.flow.assistant.application;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Risk depends on time (hours left until the deadline), so an estimate gets old even when nothing happens to the
 * task. Every few hours this job recalculates the students who have open work with a missing or old estimate.
 * Rising to HIGH publishes {@code RiskBecameHigh} as usual, so the student is warned by a notification.
 *
 * <p>Scheduling is switched on by {@code SchedulingConfig} ({@code flow.scheduling.enabled}); tests call
 * {@link #run()} directly.
 */
@Component
class RiskRefreshJob {

    private static final Logger log = LoggerFactory.getLogger(RiskRefreshJob.class);

    private final RiskService risks;
    private final StudentRiskRecalculator recalculator;
    private final Duration staleAfter;
    private final Clock clock;

    RiskRefreshJob(
            RiskService risks,
            StudentRiskRecalculator recalculator,
            @Value("${flow.assistant.risk-refresh.stale-after:PT4H}") Duration staleAfter,
            Clock clock) {
        this.risks = risks;
        this.recalculator = recalculator;
        this.staleAfter = staleAfter;
        this.clock = clock;
    }

    /** Returns how many students were recalculated successfully. */
    @Scheduled(
            initialDelayString = "${flow.assistant.risk-refresh.initial-delay:PT5M}",
            fixedDelayString = "${flow.assistant.risk-refresh.interval:PT4H}")
    public int run() {
        Instant staleBefore = clock.instant().minus(staleAfter);
        List<Long> students = risks.studentsWithStaleRisks(staleBefore);
        int refreshed =
                (int) students.stream().filter(recalculator::recalculate).count();
        log.info("Risk refresh: {} of {} students recalculated", refreshed, students.size());
        return refreshed;
    }
}
