package app.flow.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.identity.application.AuthService.LoginResult;
import app.flow.identity.domain.AccessToken;
import app.flow.identity.domain.Admin;
import app.flow.identity.domain.Role;
import app.flow.identity.domain.TokenIssuer;
import app.flow.identity.domain.UserRepository;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.password.PasswordEncoder;

class AuthServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final String STORED_HASH = "$2a$10$stored";

    private final UserRepository users = mock(UserRepository.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final TokenIssuer tokenIssuer = mock(TokenIssuer.class);

    private AuthService service;
    private Admin admin;

    @BeforeEach
    void setUp() {
        service = new AuthService(users, passwordEncoder, tokenIssuer);
        admin = new Admin("admin@flow.kg", STORED_HASH, "Админ", NOW);
    }

    @Test
    void should_returnTokenAndUser_when_passwordMatches() {
        AccessToken token = new AccessToken("jwt", NOW.plusSeconds(3600));
        when(users.findByEmail("admin@flow.kg")).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches("secret", STORED_HASH)).thenReturn(true);
        when(tokenIssuer.issue(admin, true)).thenReturn(token);

        LoginResult result = service.login(" admin@flow.kg ", "secret", true);

        assertThat(result.token()).isEqualTo(token);
        assertThat(result.user().email()).isEqualTo("admin@flow.kg");
        assertThat(result.user().role()).isEqualTo(Role.ADMIN);
    }

    @Test
    void should_throwInvalidCredentials_when_passwordWrong() {
        when(users.findByEmail("admin@flow.kg")).thenReturn(Optional.of(admin));
        when(passwordEncoder.matches("wrong", STORED_HASH)).thenReturn(false);

        assertThatThrownBy(() -> service.login("admin@flow.kg", "wrong", false))
                .isInstanceOf(InvalidCredentialsException.class);
        verify(tokenIssuer, never()).issue(any(), anyBoolean());
    }

    @Test
    void should_throwSameErrorAndStillHash_when_emailUnknown() {
        when(users.findByEmail("ghost@flow.kg")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.login("ghost@flow.kg", "secret", false))
                .isInstanceOf(InvalidCredentialsException.class)
                .hasMessage(new InvalidCredentialsException().getMessage());
        // A password check still runs, so the response time does not reveal whether the email exists.
        verify(passwordEncoder).matches(eq("secret"), any());
        verify(tokenIssuer, never()).issue(any(), anyBoolean());
    }

    @Test
    void should_rejectNullPassword_when_loggingIn() {
        assertThatThrownBy(() -> service.login("admin@flow.kg", null, false)).isInstanceOf(NullPointerException.class);
        verify(passwordEncoder, never()).matches(anyString(), anyString());
    }
}
