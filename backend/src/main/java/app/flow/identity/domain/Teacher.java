package app.flow.identity.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Instant;

/** A teacher always works in a department (enforced by {@code chk_users_teacher_department}). */
@Entity
@DiscriminatorValue("TEACHER")
public class Teacher extends User {

    static final int DEPARTMENT_MAX_LENGTH = 150;

    @Column(name = "department", length = DEPARTMENT_MAX_LENGTH)
    private String department;

    /** For Hibernate only. */
    protected Teacher() {}

    public Teacher(String email, String passwordHash, String fullName, String department, Instant createdAt) {
        super(email, passwordHash, fullName, createdAt);
        this.department = requireText(department, "department", DEPARTMENT_MAX_LENGTH);
    }

    @Override
    public Role role() {
        return Role.TEACHER;
    }

    public void moveToDepartment(String newDepartment) {
        this.department = requireText(newDepartment, "department", DEPARTMENT_MAX_LENGTH);
    }

    public String getDepartment() {
        return department;
    }
}
