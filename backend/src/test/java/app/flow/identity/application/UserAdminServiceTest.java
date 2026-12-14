package app.flow.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.identity.domain.Admin;
import app.flow.identity.domain.Role;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.User;
import app.flow.identity.domain.UserRepository;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

class UserAdminServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");

    private final UserRepository users = mock(UserRepository.class);
    private final StudyGroupDirectory groups = mock(StudyGroupDirectory.class);
    private final PasswordEncoder passwordEncoder = mock(PasswordEncoder.class);
    private final UserAdminService service =
            new UserAdminService(users, groups, passwordEncoder, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(passwordEncoder.encode(any())).thenReturn("$2a$10$hashed");
        when(users.save(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(groups.exists(7L)).thenReturn(true);
    }

    @Test
    void should_throwNotFound_when_studentGroupDoesNotExist() {
        assertThatThrownBy(() -> service.create(
                        new CreateUserCommand("s@flow.kg", "password1", "Студент", Role.STUDENT, 404L, null)))
                .isInstanceOf(NotFoundException.class)
                .hasMessageContaining("404");
        verify(users, never()).save(any());
    }

    @Test
    void should_saveHashedStudentWithClockTime_when_commandValid() {
        UserView view =
                service.create(new CreateUserCommand("S@Flow.kg", "password1", "Студент", Role.STUDENT, 7L, null));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue()).isInstanceOf(Student.class);
        assertThat(saved.getValue().getPasswordHash()).isEqualTo("$2a$10$hashed");
        assertThat(saved.getValue().getCreatedAt()).isEqualTo(NOW);
        assertThat(view.email()).isEqualTo("s@flow.kg");
        assertThat(view.role()).isEqualTo(Role.STUDENT);
    }

    @Test
    void should_throwConflict_when_emailTaken() {
        when(users.existsByEmail("taken@flow.kg")).thenReturn(true);

        assertThatThrownBy(() -> service.create(
                        new CreateUserCommand(" taken@flow.kg", "password1", "Админ", Role.ADMIN, null, null)))
                .isInstanceOf(ConflictException.class);
        verify(users, never()).save(any());
    }

    @Test
    void should_rejectPassword_when_shorterThan8() {
        assertThatThrownBy(() ->
                        service.create(new CreateUserCommand("a@flow.kg", "short", "Админ", Role.ADMIN, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("password");
    }

    @Test
    void should_rejectPassword_when_longerThan72Bytes() {
        // 37 Cyrillic letters = 74 bytes in UTF-8, although only 37 characters.
        String password = "ж".repeat(37);

        assertThatThrownBy(() ->
                        service.create(new CreateUserCommand("a@flow.kg", password, "Админ", Role.ADMIN, null, null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("72");
    }

    @Test
    void should_createAdmin_when_noAdminYet() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(false);

        boolean created = service.createInitialAdmin("root@flow.kg", "password1");

        assertThat(created).isTrue();
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).save(saved.capture());
        assertThat(saved.getValue()).isInstanceOf(Admin.class);
        assertThat(saved.getValue().getFullName()).isEqualTo(UserAdminService.INITIAL_ADMIN_NAME);
    }

    @Test
    void should_createAdmin_when_onlyNonAdminUsersExist() {
        // Issue #28: the demo seeder may fill the users table before the bootstrap runner starts.
        when(users.count()).thenReturn(7L);
        when(users.existsByRole(Role.ADMIN)).thenReturn(false);

        boolean created = service.createInitialAdmin("root@flow.kg", "password1");

        assertThat(created).isTrue();
        verify(users).save(any(Admin.class));
    }

    @Test
    void should_doNothing_when_adminAlreadyExists() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(true);

        boolean created = service.createInitialAdmin("root@flow.kg", "password1");

        assertThat(created).isFalse();
        verify(users, never()).save(any());
    }

    @Test
    void should_doNothing_when_emailTakenByNonAdmin() {
        when(users.existsByRole(Role.ADMIN)).thenReturn(false);
        when(users.existsByEmail("curator@flow.edu")).thenReturn(true);

        boolean created = service.createInitialAdmin("curator@flow.edu", "password1");

        assertThat(created).isFalse();
        verify(users, never()).save(any());
    }
}
