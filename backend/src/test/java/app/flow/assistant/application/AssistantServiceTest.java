package app.flow.assistant.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AssistantServiceTest {

    private final UserQueryService users = mock(UserQueryService.class);
    private final RiskService risks = mock(RiskService.class);
    private final PlanningService planning = mock(PlanningService.class);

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
        AssistantService service = new AssistantService(List.of(echo("a"), echo("b")), risks, planning, users);

        assertThat(service.execute(7L, "b", Map.of("x", "1")).message()).isEqualTo("7:1");
        assertThat(service.actions()).extracting(AssistantAction::id).containsExactly("a", "b");
    }

    @Test
    void should_return404_when_actionUnknown() {
        AssistantService service = new AssistantService(List.of(echo("a")), risks, planning, users);

        assertThatThrownBy(() -> service.execute(7L, "dance", Map.of())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void should_refuse_when_userIsNotStudent() {
        AssistantService service = new AssistantService(List.of(echo("a")), risks, planning, users);

        assertThatThrownBy(() -> service.execute(3L, "a", Map.of())).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.risks(3L)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void should_failAtStartup_when_twoActionsShareId() {
        assertThatThrownBy(() -> new AssistantService(List.of(echo("a"), echo("a")), risks, planning, users))
                .isInstanceOf(IllegalStateException.class);
    }
}
