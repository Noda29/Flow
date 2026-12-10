package app.flow.identity.infra;

import org.springframework.boot.context.properties.ConfigurationProperties;

/** First administrator credentials, from {@code FLOW_ADMIN_EMAIL} / {@code FLOW_ADMIN_PASSWORD}. Both optional. */
@ConfigurationProperties(prefix = "flow.bootstrap.admin")
record AdminBootstrapProperties(String email, String password) {

    boolean isConfigured() {
        return email != null && !email.isBlank() && password != null && !password.isBlank();
    }

    boolean isPartiallyConfigured() {
        return !isConfigured() && ((email != null && !email.isBlank()) || (password != null && !password.isBlank()));
    }
}
