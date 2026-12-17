package app.flow.identity.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.shared.error.TooManyRequestsException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

class LoginThrottleTest {

    private static final int MAX_FAILURES = 10;
    private static final Duration WINDOW = Duration.ofMinutes(5);
    private static final String KEY = LoginThrottle.keyOf("203.0.113.7", "student@flow.edu");

    private final MutableClock clock = new MutableClock(Instant.parse("2026-12-18T09:00:00Z"));
    private final LoginThrottle throttle = new LoginThrottle(new LoginThrottleProperties(MAX_FAILURES, WINDOW), clock);

    @Test
    void should_allowAttempts_when_failuresBelowLimit() {
        recordFailures(MAX_FAILURES - 1);

        assertThatCode(() -> throttle.requireAllowed(KEY)).doesNotThrowAnyException();
    }

    @Test
    void should_refuseWithRetryAfter_when_limitReachedInsideWindow() {
        recordFailures(MAX_FAILURES);
        clock.advance(Duration.ofMinutes(1));

        assertThatThrownBy(() -> throttle.requireAllowed(KEY))
                .isInstanceOf(TooManyRequestsException.class)
                .hasMessageContaining("Попробуйте снова через 4 мин.")
                .extracting(ex -> ((TooManyRequestsException) ex).getRetryAfter())
                .isEqualTo(Duration.ofMinutes(4));
    }

    @Test
    void should_allowAgain_when_windowEnded() {
        recordFailures(MAX_FAILURES);
        clock.advance(WINDOW);

        assertThatCode(() -> throttle.requireAllowed(KEY)).doesNotThrowAnyException();
    }

    @Test
    void should_startNewWindow_when_failureComesAfterOldWindowEnded() {
        recordFailures(MAX_FAILURES);
        clock.advance(WINDOW);

        recordFailures(1);

        assertThatCode(() -> throttle.requireAllowed(KEY)).doesNotThrowAnyException();
    }

    @Test
    void should_clearCounter_when_loginSucceeds() {
        recordFailures(MAX_FAILURES - 1);

        throttle.recordSuccess(KEY);
        recordFailures(MAX_FAILURES - 1);

        assertThatCode(() -> throttle.requireAllowed(KEY)).doesNotThrowAnyException();
    }

    @Test
    void should_countEachAddressAndEmailSeparately_when_oneKeyIsBlocked() {
        recordFailures(MAX_FAILURES);

        assertThatCode(() -> throttle.requireAllowed(LoginThrottle.keyOf("198.51.100.1", "student@flow.edu")))
                .doesNotThrowAnyException();
        assertThatCode(() -> throttle.requireAllowed(LoginThrottle.keyOf("203.0.113.7", "teacher@flow.edu")))
                .doesNotThrowAnyException();
    }

    @Test
    void should_treatEmailCaseAndSpacesAsSameKey_when_buildingKey() {
        assertThat(LoginThrottle.keyOf("203.0.113.7", "  Student@Flow.EDU ")).isEqualTo(KEY);
    }

    @Test
    void should_countEveryFailure_when_failuresComeConcurrently() throws InterruptedException {
        int threads = 8;
        int perThread = 50;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        LoginThrottle big = new LoginThrottle(new LoginThrottleProperties(threads * perThread, WINDOW), clock);
        for (int t = 0; t < threads; t++) {
            pool.execute(() -> {
                awaitQuietly(start);
                for (int i = 0; i < perThread - 1; i++) {
                    big.recordFailure(KEY);
                }
            });
        }
        start.countDown();
        pool.shutdown();
        assertThat(pool.awaitTermination(10, TimeUnit.SECONDS)).isTrue();

        // threads * (perThread - 1) failures: below the limit; eight more reach it exactly.
        assertThatCode(() -> big.requireAllowed(KEY)).doesNotThrowAnyException();
        for (int i = 0; i < threads; i++) {
            big.recordFailure(KEY);
        }
        assertThatThrownBy(() -> big.requireAllowed(KEY)).isInstanceOf(TooManyRequestsException.class);
    }

    @Test
    void should_purgeExpiredWindows_when_tooManyKeysTracked() {
        for (int i = 0; i < LoginThrottle.PURGE_THRESHOLD; i++) {
            throttle.recordFailure(LoginThrottle.keyOf("10.0.0.1", "user" + i + "@flow.edu"));
        }
        clock.advance(WINDOW);

        throttle.recordFailure(KEY);
        throttle.recordFailure(LoginThrottle.keyOf("10.0.0.2", "fresh@flow.edu"));

        assertThat(throttle.trackedKeys()).isEqualTo(2);
    }

    @Test
    void should_rejectInvalidSettings_when_propertiesBound() {
        assertThatThrownBy(() -> new LoginThrottleProperties(0, WINDOW)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginThrottleProperties(MAX_FAILURES, Duration.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new LoginThrottleProperties(MAX_FAILURES, null))
                .isInstanceOf(NullPointerException.class);
    }

    private void recordFailures(int times) {
        for (int i = 0; i < times; i++) {
            throttle.recordFailure(KEY);
        }
    }

    private static void awaitQuietly(CountDownLatch latch) {
        try {
            latch.await();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    /** A clock the test moves by hand. */
    private static final class MutableClock extends Clock {

        private Instant now;

        MutableClock(Instant now) {
            this.now = now;
        }

        void advance(Duration duration) {
            now = now.plus(duration);
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    }
}
