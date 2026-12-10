package app.flow.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Instant;

/**
 * A student always belongs to exactly one study group (enforced by {@code chk_users_student_group}).
 *
 * <p>The group is referenced by id, not by entity: {@code StudyGroup} belongs to the learning module, and
 * modules must not depend on each other's entities.
 */
@Entity
@DiscriminatorValue("STUDENT")
public class Student extends User {

    @Column(name = "group_id")
    private Long groupId;

    /** For Hibernate only. */
    protected Student() {}

    public Student(String email, String passwordHash, String fullName, Long groupId, Instant createdAt) {
        super(email, passwordHash, fullName, createdAt);
        this.groupId = requireGroup(groupId);
    }

    @Override
    public Role role() {
        return Role.STUDENT;
    }

    @Override
    public Long studyGroupId() {
        return groupId;
    }

    public void transferTo(Long newGroupId) {
        this.groupId = requireGroup(newGroupId);
    }

    public Long getGroupId() {
        return groupId;
    }

    private static Long requireGroup(Long groupId) {
        if (groupId == null) {
            throw new IllegalArgumentException("groupId: student must belong to a group");
        }
        return groupId;
    }
}
