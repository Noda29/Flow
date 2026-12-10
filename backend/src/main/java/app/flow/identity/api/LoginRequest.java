package app.flow.identity.api;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Body of {@code POST /api/auth/login}. {@code rememberMe} is optional: a missing value means {@code false}
 * (a primitive {@code boolean} would make Jackson reject the request).
 */
public record LoginRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 128) String password,
        Boolean rememberMe) {

    public LoginRequest {
        if (rememberMe == null) {
            rememberMe = false;
        }
    }
}
