package app.flow.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.flow.identity.domain.Curator;
import app.flow.identity.domain.Role;
import app.flow.identity.domain.UserRepository;
import app.flow.shared.error.NotFoundException;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class UserQueryServiceTest {

    private final UserRepository users = mock(UserRepository.class);
    private final UserQueryService service = new UserQueryService(users);

    @Test
    void should_returnView_when_userExists() {
        Curator curator = new Curator("c@flow.kg", "$2a$10$x", "Куратор", null, Instant.parse("2026-12-11T09:00:00Z"));
        when(users.findById(5L)).thenReturn(Optional.of(curator));

        UserView view = service.getById(5L);

        assertThat(view.email()).isEqualTo("c@flow.kg");
        assertThat(view.role()).isEqualTo(Role.CURATOR);
    }

    @Test
    void should_throwNotFound_when_userMissing() {
        when(users.findById(5L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getById(5L)).isInstanceOf(NotFoundException.class);
    }
}
