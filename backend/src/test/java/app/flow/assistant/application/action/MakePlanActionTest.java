package app.flow.assistant.application.action;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.assistant.application.AssistantReply;
import app.flow.assistant.application.AssistantRequest;
import app.flow.assistant.application.PlanningService;
import app.flow.assistant.application.ReplyItem;
import app.flow.assistant.domain.PlanEntry;
import app.flow.assistant.domain.PlannedDay;
import app.flow.assistant.domain.PlanningMode;
import app.flow.assistant.domain.RiskLevel;
import app.flow.assistant.domain.StudyPlan;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MakePlanActionTest {

    private static final long STUDENT = 7L;
    private static final LocalDate MONDAY = LocalDate.of(2026, 12, 14);
    private static final Instant DEADLINE = Instant.parse("2026-12-16T18:00:00Z");

    private final PlanningService planning = mock(PlanningService.class);
    private final MakePlanAction action = new MakePlanAction(planning);

    @Test
    void should_useDefaults_when_noParams() {
        when(planning.plan(STUDENT, PlanningMode.HIGHEST_RISK, 7, 2))
                .thenReturn(new StudyPlan(PlanningMode.HIGHEST_RISK, List.of(), List.of()));

        action.execute(new AssistantRequest(STUDENT, null));

        verify(planning).plan(STUDENT, PlanningMode.HIGHEST_RISK, MakePlanAction.DEFAULT_DAYS, 2);
    }

    @Test
    void should_sayPlanIsEmpty_when_noOpenTasks() {
        when(planning.plan(STUDENT, PlanningMode.EARLIEST_DEADLINE, 3, 1))
                .thenReturn(new StudyPlan(PlanningMode.EARLIEST_DEADLINE, List.of(), List.of()));

        AssistantReply reply = action.execute(
                new AssistantRequest(STUDENT, Map.of("mode", "EARLIEST_DEADLINE", "days", "3", "perDay", "1")));

        assertThat(reply.actionId()).isEqualTo("make-plan");
        assertThat(reply.items()).isEmpty();
        assertThat(reply.message()).isEqualTo("Открытых задач с дедлайном нет, план пуст");
    }

    @Test
    void should_listPlannedThenUnplanned_when_notEverythingFits() {
        PlanEntry calm = entry(1L, "ДЗ: производные", RiskLevel.LOW, true);
        PlanEntry late = entry(2L, "Триггер истории", RiskLevel.HIGH, false);
        PlanEntry leftOver = entry(3L, "Эссе", RiskLevel.MEDIUM, true);
        StudyPlan plan = new StudyPlan(
                PlanningMode.HIGHEST_RISK,
                List.of(new PlannedDay(MONDAY, List.of(late)), new PlannedDay(MONDAY.plusDays(1), List.of(calm))),
                List.of(leftOver));
        when(planning.plan(STUDENT, PlanningMode.HIGHEST_RISK, 2, 1)).thenReturn(plan);

        AssistantReply reply = action.execute(new AssistantRequest(STUDENT, Map.of("days", "2", "perDay", "1")));

        assertThat(reply.message()).isEqualTo("План на 2 дн.: задач 2, не поместилось 1");
        assertThat(reply.items())
                .extracting(ReplyItem::title)
                .containsExactly("Триггер истории", "ДЗ: производные", "Эссе");
        assertThat(reply.items()).extracting(ReplyItem::tag).containsExactly("HIGH", "LOW", "MEDIUM");
        assertThat(reply.items().get(0).detail()).endsWith("впритык к сроку или позже");
        assertThat(reply.items().get(1).detail()).doesNotContain("впритык");
        assertThat(reply.items().get(2).detail()).isEqualTo("не поместилось в план");
    }

    @Test
    void should_notMentionLeftovers_when_everythingFits() {
        StudyPlan plan = new StudyPlan(
                PlanningMode.HIGHEST_RISK,
                List.of(new PlannedDay(MONDAY, List.of(entry(1L, "Лабораторная", RiskLevel.LOW, true)))),
                List.of());
        when(planning.plan(STUDENT, PlanningMode.HIGHEST_RISK, 7, 2)).thenReturn(plan);

        AssistantReply reply = action.execute(new AssistantRequest(STUDENT, Map.of()));

        assertThat(reply.message()).isEqualTo("План на 1 дн.: задач 1");
    }

    private static PlanEntry entry(long id, String title, RiskLevel risk, boolean fits) {
        return new PlanEntry(id, id * 10, title, DEADLINE, risk, fits);
    }
}
