package app.flow.learning.domain;

import java.time.Instant;
import java.util.Objects;

/** Half-open interval {@code [from, to)}, the same semantics as {@code tstzrange '[)'} in the database. */
public record TimeRange(Instant from, Instant to) {

    public TimeRange {
        Objects.requireNonNull(from, "from must not be null");
        Objects.requireNonNull(to, "to must not be null");
        if (!to.isAfter(from)) {
            throw new IllegalArgumentException("to must be after from");
        }
    }
}
