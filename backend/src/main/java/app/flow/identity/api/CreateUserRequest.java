package app.flow.identity.api;

import app.flow.identity.application.CreateUserCommand;
import app.flow.identity.domain.Role;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/admin/users}. */
public record CreateUserRequest(
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 200) String fullName,
        @NotNull Role role,

        @Schema(description = "Обязательно для STUDENT, запрещено для остальных ролей")
        Long groupId,

        @Schema(description = "Обязательно для TEACHER, необязательно для CURATOR, запрещено для остальных")
        @Size(max = 150)
        String department) {

    CreateUserCommand toCommand() {
        return new CreateUserCommand(email, password, fullName, role, groupId, department);
    }
}
