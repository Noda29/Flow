package app.flow.assistant.application;

import app.flow.assistant.domain.PlanCandidate;
import app.flow.assistant.domain.PlanningMode;
import app.flow.assistant.domain.PlanningStrategy;
import app.flow.assistant.domain.StoredRisk;
import app.flow.assistant.domain.StudyPlan;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Builds a study plan from the student's open, risk-scored assignments with the chosen strategy. */
@Service
public class PlanningService {

    private final Map<PlanningMode, PlanningStrategy> strategies = new EnumMap<>(PlanningMode.class);
    private final RiskService risks;
    private final Clock clock;
    private final ZoneId zone;

    public PlanningService(List<PlanningStrategy> strategies, RiskService risks, Clock clock, ZoneId zone) {
        strategies.forEach(s -> {
            if (this.strategies.put(s.mode(), s) != null) {
                throw new IllegalStateException("Two planning strategies for " + s.mode());
            }
        });
        Set<PlanningMode> missing = EnumSet.allOf(PlanningMode.class);
        missing.removeAll(this.strategies.keySet());
        if (!missing.isEmpty()) {
            throw new IllegalStateException("No planning strategy for " + missing);
        }
        this.risks = risks;
        this.clock = clock;
        this.zone = zone;
    }

    @Transactional(readOnly = true)
    public StudyPlan plan(Long studentId, PlanningMode mode, int days, int perDay) {
        return plan(risks.risksOf(studentId), mode, days, perDay);
    }

    /** The same plan from estimates the caller has already read (no database access). */
    public StudyPlan plan(List<StoredRisk> stored, PlanningMode mode, int days, int perDay) {
        List<PlanCandidate> candidates = stored.stream()
                .map(r -> new PlanCandidate(r.assignmentId(), r.taskId(), r.title(), r.deadline(), r.score()))
                .toList();
        return strategies.get(mode).plan(candidates, LocalDate.now(clock.withZone(zone)), days, perDay, zone);
    }
}
