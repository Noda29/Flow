package app.flow.identity.api;

import app.flow.identity.application.UserQueryService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@Tag(name = "Users", description = "Пользователи")
class UserController {

    private final UserQueryService userQueryService;

    UserController(UserQueryService userQueryService) {
        this.userQueryService = userQueryService;
    }

    /** The JWT is already verified by Spring Security; its {@code sub} claim is the user id. */
    @GetMapping("/me")
    @Operation(summary = "Текущий пользователь по токену")
    UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return UserResponse.from(userQueryService.getById(Long.valueOf(jwt.getSubject())));
    }
}
