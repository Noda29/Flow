package app.flow.identity.domain;

import java.time.Instant;

/**
 * Everything needed to create any kind of user. Subtype-specific fields ({@code groupId}, {@code department}) are
 * {@code null} when the role does not use them.
 */
public record UserDraft(
        String email, String passwordHash, String fullName, Long groupId, String department, Instant createdAt) {}
