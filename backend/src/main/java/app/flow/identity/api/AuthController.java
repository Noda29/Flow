package app.flow.identity.api;

import app.flow.identity.application.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@Tag(name = "Auth", description = "Вход в систему")
class AuthController {

    private final AuthService authService;

    AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * The client address counts failed attempts: after {@code flow.security.login-throttle.max-failures} failures
     * within the window the answer is 429. Behind the Railway proxy it is the real client address, taken from
     * {@code X-Forwarded-For} by the server ({@code server.forward-headers-strategy: native}).
     */
    @PostMapping("/login")
    @Operation(summary = "Войти по email и паролю, получить JWT")
    LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        return LoginResponse.from(
                authService.login(request.email(), request.password(), request.rememberMe(), http.getRemoteAddr()));
    }
}
