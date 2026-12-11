package app.flow.learning.domain;

import static app.flow.shared.domain.Texts.requireText;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

/**
 * Study group, e.g. {@code D-23-2}. The curator is referenced by id: users belong to the identity module.
 *
 * <p>Not mapped: {@code curator_role} (constant filled by the DB default, used only by the role-checking FK) and
 * {@code updated_at} (owned by the trigger).
 */
@Entity
@Table(name = "study_groups")
public class StudyGroup {

    static final int CODE_MAX_LENGTH = 20;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "code", nullable = false, length = CODE_MAX_LENGTH)
    private String code;

    @Column(name = "curator_id")
    private Long curatorId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected StudyGroup() {}

    public StudyGroup(String code, Instant createdAt) {
        this.code = normalizeCode(code);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public void rename(String newCode) {
        this.code = normalizeCode(newCode);
    }

    /** The database additionally checks that the user really is a CURATOR. */
    public void assignCurator(Long curatorUserId) {
        if (curatorUserId == null) {
            throw new IllegalArgumentException("curatorId must not be null; use removeCurator()");
        }
        this.curatorId = curatorUserId;
    }

    public void removeCurator() {
        this.curatorId = null;
    }

    public boolean isCuratedBy(Long userId) {
        return curatorId != null && curatorId.equals(userId);
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Long getCuratorId() {
        return curatorId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    // Group codes are written in upper case: "d-23-2" and "D-23-2" are the same group.
    private static String normalizeCode(String code) {
        return requireText(code, "code", CODE_MAX_LENGTH).toUpperCase(Locale.ROOT);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof StudyGroup other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return StudyGroup.class.hashCode();
    }

    @Override
    public String toString() {
        return "StudyGroup{id=" + id + ", code=" + code + "}";
    }
}
