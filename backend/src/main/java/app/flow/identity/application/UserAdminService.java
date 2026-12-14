package app.flow.identity.application;

import app.flow.identity.domain.Role;
import app.flow.identity.domain.User;
import app.flow.identity.domain.UserDraft;
import app.flow.identity.domain.UserFactory;
import app.flow.identity.domain.UserRepository;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.NotFoundException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Account management by an administrator. There is no self-registration in FLOW. */
@Service
public class UserAdminService {

    static final int MIN_PASSWORD_LENGTH = 8;
    // BCrypt ignores everything after 72 bytes, so longer passwords would give a false sense of security.
    static final int MAX_PASSWORD_BYTES = 72;
    static final String INITIAL_ADMIN_NAME = "Администратор";

    private static final Logger log = LoggerFactory.getLogger(UserAdminService.class);

    private final UserRepository users;
    private final StudyGroupDirectory groups;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;
    private final UserFactory userFactory = new UserFactory();

    public UserAdminService(
            UserRepository users, StudyGroupDirectory groups, PasswordEncoder passwordEncoder, Clock clock) {
        this.users = users;
        this.groups = groups;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @Transactional
    public UserView create(CreateUserCommand command) {
        Objects.requireNonNull(command, "command must not be null");
        requireAcceptablePassword(command.rawPassword());
        if (command.email() != null && users.existsByEmail(command.email().strip())) {
            throw new ConflictException("Пользователь с таким email уже существует");
        }

        UserDraft draft = new UserDraft(
                command.email(),
                passwordEncoder.encode(command.rawPassword()),
                command.fullName(),
                command.groupId(),
                command.department(),
                clock.instant());
        // The factory checks role invariants first (e.g. a teacher with a group is a 400), only then the group lookup.
        User user = userFactory.create(command.role(), draft);
        if (command.groupId() != null && !groups.exists(command.groupId())) {
            throw new NotFoundException("Группа " + command.groupId() + " не найдена");
        }
        User saved = users.save(user);

        log.info("User created: id={}, role={}", saved.getId(), saved.role());
        return UserView.of(saved);
    }

    /**
     * Creates the initial administrator unless an account with role {@link Role#ADMIN} already exists. Safe to call on
     * every startup. Checks for an admin rather than for an empty {@code users} table, because other startup runners
     * (e.g. the demo seeder) may create non-admin users first.
     *
     * <p>If the email already belongs to a non-admin account, nothing is created: the startup must not fail on it.
     *
     * @return {@code true} if the admin was created
     */
    @Transactional
    public boolean createInitialAdmin(String email, String rawPassword) {
        if (users.existsByRole(Role.ADMIN)) {
            return false;
        }
        if (email != null && users.existsByEmail(email.strip())) {
            log.warn("Initial admin not created: the email is already used by a non-admin account");
            return false;
        }
        create(new CreateUserCommand(email, rawPassword, INITIAL_ADMIN_NAME, Role.ADMIN, null, null));
        return true;
    }

    private static void requireAcceptablePassword(String rawPassword) {
        if (rawPassword == null || rawPassword.length() < MIN_PASSWORD_LENGTH) {
            throw new IllegalArgumentException("password must be at least " + MIN_PASSWORD_LENGTH + " characters");
        }
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new IllegalArgumentException("password must be at most " + MAX_PASSWORD_BYTES + " bytes");
        }
    }
}
