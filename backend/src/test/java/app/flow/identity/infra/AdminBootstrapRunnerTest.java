package app.flow.identity.infra;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import app.flow.identity.application.UserAdminService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;

class AdminBootstrapRunnerTest {

    private final UserAdminService service = mock(UserAdminService.class);

    @Test
    void should_createInitialAdmin_when_bothVariablesSet() {
        run(new AdminBootstrapProperties("root@flow.kg", "password1"));

        verify(service).createInitialAdmin("root@flow.kg", "password1");
    }

    @Test
    void should_skip_when_nothingConfigured() {
        run(new AdminBootstrapProperties("", ""));

        verify(service, never()).createInitialAdmin(any(), any());
    }

    @Test
    void should_skip_when_onlyEmailConfigured() {
        run(new AdminBootstrapProperties("root@flow.kg", null));

        verify(service, never()).createInitialAdmin(any(), any());
    }

    @Test
    void should_rejectStartup_when_passwordIsExamplePlaceholder() {
        assertThatThrownBy(
                        () -> new AdminBootstrapProperties("admin@flow.local", "change-me-to-a-strong-admin-password"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FLOW_ADMIN_PASSWORD");
    }

    private void run(AdminBootstrapProperties properties) {
        new AdminBootstrapRunner(properties, service).run(new DefaultApplicationArguments());
    }
}
