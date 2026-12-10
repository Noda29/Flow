package app.flow.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Instant;

/**
 * A curator supervises study groups. Unlike a teacher, the department is optional ({@code null} = not set);
 * a blank value is rejected rather than stored.
 */
@Entity
@DiscriminatorValue("CURATOR")
public class Curator extends User {

    @Column(name = "department", length = Teacher.DEPARTMENT_MAX_LENGTH)
    private String department;

    /** For Hibernate only. */
    protected Curator() {}

    public Curator(String email, String passwordHash, String fullName, String department, Instant createdAt) {
        super(email, passwordHash, fullName, createdAt);
        this.department = optionalDepartment(department);
    }

    @Override
    public Role role() {
        return Role.CURATOR;
    }

    /** Pass {@code null} to clear the department. */
    public void changeDepartment(String newDepartment) {
        this.department = optionalDepartment(newDepartment);
    }

    public String getDepartment() {
        return department;
    }

    private static String optionalDepartment(String department) {
        return department == null ? null : requireText(department, "department", Teacher.DEPARTMENT_MAX_LENGTH);
    }
}
