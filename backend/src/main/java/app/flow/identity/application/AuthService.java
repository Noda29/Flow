package app.flow.identity.application;

import app.flow.identity.domain.AccessToken;
import app.flow.identity.domain.TokenIssuer;
import app.flow.identity.domain.User;
import app.flow.identity.domain.UserRepository;
import java.util.Objects;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Login use case: checks the password and issues an access token. Failed attempts are counted by {@link LoginThrottle};
 * once a client used up its attempts for an email, the login is refused (429) before the password is even checked.
 */
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenIssuer tokenIssuer;
    private final LoginThrottle throttle;
    // Compared against when the email is unknown, so both failure paths take about the same time.
    private final String dummyHash;

    public AuthService(
            UserRepository users, PasswordEncoder passwordEncoder, TokenIssuer tokenIssuer, LoginThrottle throttle) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenIssuer = tokenIssuer;
        this.throttle = throttle;
        this.dummyHash = passwordEncoder.encode("timing-equalizer-not-a-real-password");
    }

    /**
     * @param clientAddress network address of the caller, used only to count failed attempts
     * @throws InvalidCredentialsException wrong email or password
     * @throws app.flow.shared.error.TooManyRequestsException too many failed attempts for this address and email
     */
    @Transactional(readOnly = true)
    public LoginResult login(String email, String rawPassword, boolean rememberMe, String clientAddress) {
        Objects.requireNonNull(email, "email must not be null");
        Objects.requireNonNull(rawPassword, "password must not be null");
        String attemptKey = LoginThrottle.keyOf(clientAddress, email);
        throttle.requireAllowed(attemptKey);

        Optional<User> found = users.findByEmail(email.strip());
        if (found.isEmpty()) {
            passwordEncoder.matches(rawPassword, dummyHash);
            throttle.recordFailure(attemptKey);
            throw new InvalidCredentialsException();
        }
        User user = found.get();
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throttle.recordFailure(attemptKey);
            throw new InvalidCredentialsException();
        }

        throttle.recordSuccess(attemptKey);
        AccessToken token = tokenIssuer.issue(user, rememberMe);
        return new LoginResult(token, UserView.of(user));
    }

    public record LoginResult(AccessToken token, UserView user) {}
}
