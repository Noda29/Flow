package app.flow.assistant.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.Test;

/** What every planning strategy guarantees; subclasses only state their order. */
abstract class PlanningStrategyContractTest {

    static final ZoneId BISHKEK = ZoneId.of("Asia/Bishkek");
    static final LocalDate TODAY = LocalDate.of(2026, 12, 14); // Monday

    protected abstract PlanningStrategy strategy();

    /** Deadline at 18:00 Bishkek time, {@code days} after today. */
    static Instant dueIn(int days) {
        return TODAY.plusDays(days).atTime(18, 0).atZone(BISHKEK).toInstant();
    }

    static PlanCandidate candidate(long id, int dueInDays, double risk) {
        return new PlanCandidate(
                id, id * 10, "Задача " + id, dueIn(dueInDays), RiskScore.of(risk, ScorerKind.RULE_BASED));
    }

    @Test
    void should_returnEveryDayEvenEmpty_when_planning() {
        StudyPlan plan = strategy().plan(List.of(candidate(1, 3, 0.5)), TODAY, 5, 2, BISHKEK);

        assertThat(plan.days())
                .extracting(PlannedDay::day)
                .containsExactly(TODAY, TODAY.plusDays(1), TODAY.plusDays(2), TODAY.plusDays(3), TODAY.plusDays(4));
        assertThat(plan.mode()).isEqualTo(strategy().mode());
    }

    @Test
    void should_neverExceedDailyCapacity_when_manyTasks() {
        List<PlanCandidate> five = List.of(
                candidate(1, 6, 0.1),
                candidate(2, 6, 0.2),
                candidate(3, 6, 0.3),
                candidate(4, 6, 0.4),
                candidate(5, 6, 0.5));

        StudyPlan plan = strategy().plan(five, TODAY, 7, 2, BISHKEK);

        assertThat(plan.days()).allSatisfy(d -> assertThat(d.entries()).hasSizeLessThanOrEqualTo(2));
        assertThat(plan.days().stream().mapToInt(d -> d.entries().size()).sum()).isEqualTo(5);
        assertThat(plan.unplanned()).isEmpty();
    }

    @Test
    void should_listLeftovers_when_horizonTooShort() {
        StudyPlan plan = strategy()
                .plan(List.of(candidate(1, 1, 0.9), candidate(2, 2, 0.8), candidate(3, 3, 0.7)), TODAY, 1, 2, BISHKEK);

        assertThat(plan.days().getFirst().entries()).hasSize(2);
        assertThat(plan.unplanned())
                .hasSize(1)
                .allSatisfy(e -> assertThat(e.fitsBeforeDeadline()).isFalse());
    }

    @Test
    void should_flagTaskPlannedOnOrAfterItsDueDay_when_tooLate() {
        StudyPlan plan = strategy().plan(List.of(candidate(1, 0, 0.5)), TODAY, 3, 1, BISHKEK);

        assertThat(plan.days().getFirst().entries().getFirst().fitsBeforeDeadline())
                .isFalse();
    }

    @Test
    void should_useLocalDueDate_when_deadlineIsEarlyMorningLocally() {
        // 01:00 on Wednesday in Bishkek is still Tuesday in UTC: the due day must be Wednesday.
        Instant wednesdayNight = TODAY.plusDays(2).atTime(1, 0).atZone(BISHKEK).toInstant();
        PlanCandidate c = new PlanCandidate(1L, 10L, "Ночью", wednesdayNight, RiskScore.of(0.5, ScorerKind.ONNX));

        // Planned on Tuesday: before Wednesday locally. With the UTC date (Tuesday) it would wrongly be "too late".
        StudyPlan plan = strategy().plan(List.of(c), TODAY.plusDays(1), 2, 1, BISHKEK);

        assertThat(plan.days().getFirst().entries().getFirst().fitsBeforeDeadline())
                .isTrue();
    }

    @Test
    void should_rejectNonsenseLimits_when_planning() {
        assertThatThrownBy(() -> strategy().plan(List.of(), TODAY, 0, 2, BISHKEK))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> strategy().plan(List.of(), TODAY, 7, 0, BISHKEK))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_returnEmptyDays_when_nothingToPlan() {
        StudyPlan plan = strategy().plan(List.of(), TODAY, 3, 2, BISHKEK);

        assertThat(plan.days()).allSatisfy(d -> assertThat(d.entries()).isEmpty());
        assertThat(plan.unplanned()).isEmpty();
    }
}
