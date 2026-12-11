package app.flow.tasks.domain;

import app.flow.tasks.domain.grading.GradedWork;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

/**
 * «Мои задачи»: a student's own task. Course and deadline are optional, nobody reviews it, and it is always assigned
 * to its author and only to them.
 */
@Entity
@DiscriminatorValue("PERSONAL")
public class PersonalTask extends Task {

    /** For Hibernate only. */
    protected PersonalTask() {}

    public PersonalTask(
            String title,
            String description,
            Long studentId,
            Long courseOfferingId,
            Instant deadline,
            Instant createdAt) {
        super(title, description, studentId, courseOfferingId, deadline, createdAt);
        assignTo(List.of(studentId));
    }

    @Override
    public TaskKind kind() {
        return TaskKind.PERSONAL;
    }

    @Override
    public boolean requiresReview() {
        return false;
    }

    @Override
    public boolean belongsToCourse() {
        return false;
    }

    @Override
    public boolean isGraded() {
        return false;
    }

    @Override
    void requireValidScore(BigDecimal score) {
        throw new IllegalArgumentException("personal tasks are not graded");
    }

    // Unreachable: requireValidScore never lets a personal assignment get a score.
    @Override
    GradedWork toGradedWork(BigDecimal score) {
        throw new IllegalStateException("personal tasks are not graded");
    }

    @Override
    protected int minAssignees() {
        return 1;
    }
}
