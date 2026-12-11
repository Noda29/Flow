package app.flow.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Base type of every account. All subtypes are stored in one table ({@code SINGLE_TABLE}); the {@code role}
 * column tells Hibernate which subclass to instantiate.
 *
 * <p>{@code updated_at} is intentionally not mapped: it is owned by the {@code trg_set_updated_at} trigger.
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "role", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class User {

    static final int EMAIL_MAX_LENGTH = 255;
    static final int FULL_NAME_MAX_LENGTH = 200;
    static final int PASSWORD_HASH_MAX_LENGTH = 100;

    private static final Pattern EMAIL_PATTERN = Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "email", nullable = false, length = EMAIL_MAX_LENGTH)
    private String email;

    @Column(name = "password_hash", nullable = false, length = PASSWORD_HASH_MAX_LENGTH)
    private String passwordHash;

    @Column(name = "full_name", nullable = false, length = FULL_NAME_MAX_LENGTH)
    private String fullName;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected User() {}

    protected User(String email, String passwordHash, String fullName, Instant createdAt) {
        this.email = normalizeEmail(email);
        this.passwordHash = requireText(passwordHash, "passwordHash", PASSWORD_HASH_MAX_LENGTH);
        this.fullName = requireText(fullName, "fullName", FULL_NAME_MAX_LENGTH);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    /** Role of this account. Each subtype answers for itself, so callers never switch on the class. */
    public abstract Role role();

    /**
     * Study group the user belongs to, or {@code null} for roles that are not members of a group. Only
     * {@link Student} overrides it, so callers never need {@code instanceof Student}.
     */
    public Long studyGroupId() {
        return null;
    }

    public void rename(String newFullName) {
        this.fullName = requireText(newFullName, "fullName", FULL_NAME_MAX_LENGTH);
    }

    /** Accepts an already hashed password; hashing is an infrastructure concern. */
    public void changePasswordHash(String newPasswordHash) {
        this.passwordHash = requireText(newPasswordHash, "passwordHash", PASSWORD_HASH_MAX_LENGTH);
    }

    public Long getId() {
        return id;
    }

    public String getEmail() {
        return email;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getFullName() {
        return fullName;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    /** Trims the value and checks it is non-blank and fits the column. */
    protected static String requireText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        String trimmed = value.strip();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(field + " must be at most " + maxLength + " characters");
        }
        return trimmed;
    }

    private static String normalizeEmail(String email) {
        String normalized = requireText(email, "email", EMAIL_MAX_LENGTH).toLowerCase(Locale.ROOT);
        if (!EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new IllegalArgumentException("email has invalid format");
        }
        return normalized;
    }

    // Identity is the database id; transient (unsaved) users are equal only to themselves.
    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof User other)) {
            return false;
        }
        return id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return User.class.hashCode();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id + ", role=" + role() + "}";
    }
}
