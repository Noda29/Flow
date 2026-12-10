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

/** Login use case: checks the password and issues an access token. */
@Service
public class AuthService {

    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenIssuer tokenIssuer;
    // Compared against when the email is unknown, so both failure paths take about the same time.
    private final String dummyHash;

    public AuthService(UserRepository users, PasswordEncoder passwordEncoder, TokenIssuer tokenIssuer) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokenIssuer = tokenIssuer;
        this.dummyHash = passwordEncoder.encode("timing-equalizer-not-a-real-password");
    }

    @Transactional(readOnly = true)
    public LoginResult login(String email, String rawPassword, boolean rememberMe) {
        Objects.requireNonNull(email, "email must not be null");
        Objects.requireNonNull(rawPassword, "password must not be null");

        Optional<User> found = users.findByEmail(email.strip());
        if (found.isEmpty()) {
            passwordEncoder.matches(rawPassword, dummyHash);
            throw new InvalidCredentialsException();
        }
        User user = found.get();
        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new InvalidCredentialsException();
        }

        AccessToken token = tokenIssuer.issue(user, rememberMe);
        return new LoginResult(token, UserView.of(user));
    }

    public record LoginResult(AccessToken token, UserView user) {}
}
