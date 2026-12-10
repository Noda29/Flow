package app.flow.identity.domain;

import java.time.Instant;
import java.util.Objects;

/** Issued access token: opaque value for the client plus its expiry moment. */
public record AccessToken(String value, Instant expiresAt) {

    public AccessToken {
        Objects.requireNonNull(value, "value must not be null");
        Objects.requireNonNull(expiresAt, "expiresAt must not be null");
    }
}
