package app.flow.identity.domain;

/** Port: issues an access token for an authenticated user. The JWT implementation lives in infra. */
public interface TokenIssuer {

    /**
     * @param user a persisted user (must have an id)
     * @param rememberMe {@code true} for the long-lived token ("Запомнить меня")
     */
    AccessToken issue(User user, boolean rememberMe);
}
