package app.flow.identity.api;

import app.flow.identity.application.UserAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Admin-only (enforced for {@code /api/admin/**} in {@code SecurityConfig}). */
@RestController
@RequestMapping("/api/admin/users")
@Tag(name = "Admin: users", description = "Управление учётными записями (только ADMIN)")
class AdminUserController {

    private final UserAdminService userAdminService;

    AdminUserController(UserAdminService userAdminService) {
        this.userAdminService = userAdminService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createUser", summary = "Создать пользователя (студент, преподаватель, куратор, админ)")
    UserResponse create(@Valid @RequestBody CreateUserRequest request) {
        return UserResponse.from(userAdminService.create(request.toCommand()));
    }
}
