package app.flow.identity.application;

import app.flow.identity.domain.Role;

/** Input for creating a user. {@code rawPassword} is plain text here and is hashed by the service. */
public record CreateUserCommand(
        String email, String rawPassword, String fullName, Role role, Long groupId, String department) {}
