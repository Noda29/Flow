package app.flow.identity.application;

import java.time.Duration;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Login brute-force protection, bound from {@code flow.security.login-throttle.*}.
 *
 * @param maxFailures failed logins allowed per client address and email within {@code window}
 * @param window time window that starts with the first failure; the block lifts when it ends
 */
@ConfigurationProperties(prefix = "flow.security.login-throttle")
public record LoginThrottleProperties(int maxFailures, Duration window) {

    public LoginThrottleProperties {
        if (maxFailures < 1) {
            throw new IllegalArgumentException("flow.security.login-throttle.max-failures must be at least 1");
        }
        Objects.requireNonNull(window, "flow.security.login-throttle.window must be set");
        if (window.isZero() || window.isNegative()) {
            throw new IllegalArgumentException("flow.security.login-throttle.window must be positive");
        }
    }
}
