package app.flow.identity.application;

import app.flow.shared.error.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Brute-force protection of the login: counts failed attempts per client address and email in memory.
 *
 * <p>The first failure opens a window of {@code window} length; after {@code maxFailures} failures inside it every
 * further attempt is refused with 429 until the window ends, without even checking the password. A successful login
 * clears the counter. The key holds both the address and the email, so one attacker cannot lock a user out for
 * everybody, and one address cannot try many passwords against the same account.
 *
 * <p>Thread-safe: every counter update is an atomic {@link ConcurrentMap#compute}. Two attempts racing past the check
 * may push a counter one or two above the limit, which does not weaken the protection. State lives in this instance
 * only, so it resets on restart and is not shared between replicas (one replica is deployed).
 */
@Component
@EnableConfigurationProperties(LoginThrottleProperties.class)
public class LoginThrottle {

    /** Above this many tracked keys, expired windows are purged on the next failure, so memory stays bounded. */
    static final int PURGE_THRESHOLD = 10_000;

    private final int maxFailures;
    private final Duration window;
    private final Clock clock;
    private final ConcurrentMap<String, FailureWindow> failures = new ConcurrentHashMap<>();

    public LoginThrottle(LoginThrottleProperties properties, Clock clock) {
        this.maxFailures = properties.maxFailures();
        this.window = properties.window();
        this.clock = clock;
    }

    /** The counter key: client address plus the email as the user would type it in any case. */
    public static String keyOf(String clientAddress, String email) {
        String address = clientAddress == null ? "unknown" : clientAddress;
        String normalizedEmail = email == null ? "" : email.strip().toLowerCase(Locale.ROOT);
        return address + '|' + normalizedEmail;
    }

    /** @throws TooManyRequestsException if the key used up its failures and the window is still open */
    public void requireAllowed(String key) {
        Instant now = clock.instant();
        FailureWindow current = failures.get(key);
        if (current != null && current.isOpenAt(now, window) && current.count() >= maxFailures) {
            Duration retryAfter = Duration.between(now, current.start().plus(window));
            throw new TooManyRequestsException(
                    "Слишком много неудачных попыток входа. Попробуйте снова через " + minutes(retryAfter) + " мин.",
                    retryAfter);
        }
    }

    public void recordFailure(String key) {
        Instant now = clock.instant();
        failures.compute(
                key,
                (k, current) -> current == null || !current.isOpenAt(now, window)
                        ? new FailureWindow(now, 1)
                        : current.plusOne());
        if (failures.size() > PURGE_THRESHOLD) {
            failures.values().removeIf(w -> !w.isOpenAt(now, window));
        }
    }

    public void recordSuccess(String key) {
        failures.remove(key);
    }

    /** Number of keys currently tracked (for tests of the purge). */
    int trackedKeys() {
        return failures.size();
    }

    private static long minutes(Duration duration) {
        long seconds = Math.max(duration.toSeconds(), 1);
        return (seconds + 59) / 60;
    }

    /** Failures counted since {@code start}. */
    private record FailureWindow(Instant start, int count) {

        boolean isOpenAt(Instant now, Duration length) {
            return now.isBefore(start.plus(length));
        }

        FailureWindow plusOne() {
            return new FailureWindow(start, count + 1);
        }
    }
}
