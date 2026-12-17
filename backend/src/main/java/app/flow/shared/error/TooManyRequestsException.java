package app.flow.shared.error;

import java.time.Duration;
import java.util.Objects;

/**
 * The caller has to wait before trying again (e.g. too many failed logins). Mapped to HTTP 429 with a
 * {@code Retry-After} header by the global exception handler.
 */
public class TooManyRequestsException extends RuntimeException {

    private final Duration retryAfter;

    public TooManyRequestsException(String message, Duration retryAfter) {
        super(message);
        this.retryAfter = Objects.requireNonNull(retryAfter, "retryAfter must not be null");
    }

    /** How long the caller should wait; never negative. */
    public Duration getRetryAfter() {
        return retryAfter.isNegative() ? Duration.ZERO : retryAfter;
    }
}
