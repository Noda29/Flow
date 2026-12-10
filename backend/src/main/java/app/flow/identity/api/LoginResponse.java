package app.flow.identity.api;

import app.flow.identity.application.AuthService.LoginResult;
import java.time.Instant;

/** Successful login: the client sends {@code accessToken} as {@code Authorization: Bearer ...}. */
public record LoginResponse(String accessToken, String tokenType, Instant expiresAt, UserResponse user) {

    static LoginResponse from(LoginResult result) {
        return new LoginResponse(
                result.token().value(), "Bearer", result.token().expiresAt(), UserResponse.from(result.user()));
    }
}
