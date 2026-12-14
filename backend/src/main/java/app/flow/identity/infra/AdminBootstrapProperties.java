package app.flow.identity.infra;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** First administrator credentials, from {@code FLOW_ADMIN_EMAIL} / {@code FLOW_ADMIN_PASSWORD}. Both optional. */
@ConfigurationProperties(prefix = "flow.bootstrap.admin")
record AdminBootstrapProperties(String email, String password) {

    /** Prefix of the placeholders in .env*.example; an admin with such a password would have a public password. */
    static final String PLACEHOLDER_PREFIX = "change-me";

    AdminBootstrapProperties {
        if (password != null && password.startsWith(PLACEHOLDER_PREFIX)) {
            throw new IllegalArgumentException(
                    "flow.bootstrap.admin.password (FLOW_ADMIN_PASSWORD) is still the example placeholder");
        }
    }

    boolean isConfigured() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }

    boolean isPartiallyConfigured() {
        return !isConfigured() && ((email != null && !email.isBlank()) || (password != null && !password.isBlank()));
    }
}
