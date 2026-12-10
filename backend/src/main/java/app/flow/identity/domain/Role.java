package app.flow.identity.domain;

/**
 * User role. Each constant name equals the {@code @DiscriminatorValue} of the matching {@link User} subtype
 * and the value stored in {@code users.role}.
 */
public enum Role {
    STUDENT,
    TEACHER,
    CURATOR,
    ADMIN
}
