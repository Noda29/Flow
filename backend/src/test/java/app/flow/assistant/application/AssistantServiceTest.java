package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.ScorerKind;
import app.flow.assistant.domain.StoredRisk;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AssistantServiceTest {

    private final UserQueryService users = mock(UserQueryService.class);
    private final RiskService risks = mock(RiskService.class);
    private final PlanningService planning = mock(PlanningService.class);
    private final StudentRiskRecalculator recalculator = mock(StudentRiskRecalculator.class);

    /** A command that echoes its parameters, to see that the dispatcher passes them through. */
    private static AssistantAction echo(String id) {
        return new AssistantAction() {
            @Override
            public String id() {
                return id;
            }

            @Override
            public String title() {
                return "Эхо";
            }

            @Override
            public String description() {
                return "";
            }

            @Override
            public AssistantReply execute(AssistantRequest request) {
                return new AssistantReply(
                        id, request.userId() + ":" + request.params().get("x"), List.of());
            }
        };
    }

    @BeforeEach
    void setUp() {
        when(users.getById(7L)).thenReturn(new UserView(7L, "s@flow.kg", "Анна", Role.STUDENT, 11L));
        when(users.getById(3L)).thenReturn(new UserView(3L, "t@flow.kg", "Преподаватель", Role.TEACHER, null));
    }

    @Test
    void should_dispatchToActionById_when_studentAsks() {
        AssistantService service =
                new AssistantService(List.of(echo("a"), echo("b")), risks, planning, users, recalculator);

        assertThat(service.execute(7L, "b", Map.of("x", "1")).message()).isEqualTo("7:1");
        assertThat(service.actions()).extracting(AssistantAction::id).containsExactly("a", "b");
    }

    @Test
    void should_return404_when_actionUnknown() {
        AssistantService service = new AssistantService(List.of(echo("a")), risks, planning, users, recalculator);

        assertThatThrownBy(() -> service.execute(7L, "dance", Map.of())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void should_refuse_when_userIsNotStudent() {
        AssistantService service = new AssistantService(List.of(echo("a")), risks, planning, users, recalculator);

        assertThatThrownBy(() -> service.execute(3L, "a", Map.of())).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.risks(3L)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.explainedRisks(3L)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void should_attachReasonsByAssignment_when_explainingRisks() {
        Instant at = Instant.parse("2026-12-11T09:00:00Z");
        StoredRisk urgent = new StoredRisk(1L, 10L, "Эссе", at, RiskScore.of(0.9, ScorerKind.ONNX), at);
        StoredRisk calm = new StoredRisk(2L, 20L, "Проект", at, RiskScore.of(0.1, ScorerKind.ONNX), at);
        when(risks.snapshotOf(7L))
                .thenReturn(
                        new RiskSnapshot(List.of(urgent, calm), Map.of(1L, List.of("До дедлайна менее 24 ч")), false));
        AssistantService service = new AssistantService(List.of(echo("a")), risks, planning, users, recalculator);

        List<ExplainedRisk> explained = service.explainedRisks(7L);

        assertThat(explained).extracting(ExplainedRisk::risk).containsExactly(urgent, calm);
        assertThat(explained.get(0).reasons()).containsExactly("До дедлайна менее 24 ч");
        assertThat(explained.get(1).reasons()).isEmpty();
        verify(recalculator, never()).recalculate(7L);
    }

    @Test
    void should_recalculateAndReread_when_snapshotIsOutdated() {
        Instant at = Instant.parse("2026-12-11T09:00:00Z");
        StoredRisk stale = new StoredRisk(1L, 10L, "Эссе", at, RiskScore.of(0.2, ScorerKind.ONNX), at.minusSeconds(60));
        StoredRisk fresh = new StoredRisk(1L, 10L, "Эссе", at, RiskScore.of(1.0, ScorerKind.RULE_BASED), at);
        when(risks.snapshotOf(7L))
                .thenReturn(new RiskSnapshot(List.of(stale), Map.of(1L, List.of("Дедлайн уже прошёл")), true))
                .thenReturn(new RiskSnapshot(List.of(fresh), Map.of(1L, List.of("Дедлайн уже прошёл")), false));
        when(recalculator.recalculate(7L)).thenReturn(true);
        AssistantService service = new AssistantService(List.of(echo("a")), risks, planning, users, recalculator);

        List<ExplainedRisk> explained = service.explainedRisks(7L);

        verify(recalculator).recalculate(7L);
        assertThat(explained).singleElement().satisfies(e -> {
            assertThat(e.risk().score().probability()).isEqualTo(1.0);
            assertThat(e.reasons()).containsExactly("Дедлайн уже прошёл");
        });
    }

    @Test
    void should_failAtStartup_when_twoActionsShareId() {
        assertThatThrownBy(
                        () -> new AssistantService(List.of(echo("a"), echo("a")), risks, planning, users, recalculator))
                .isInstanceOf(IllegalStateException.class);
    }
}
