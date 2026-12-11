package app.flow.tasks.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Collection;

/**
 * «Групповые»: team work set by a teacher within a course. A team has at least two students; each member still has
 * their own assignment, status and score, so the teacher sees who has handed in.
 */
@Entity
@DiscriminatorValue("GROUP")
public class GroupTask extends ReviewedTask {

    static final int MIN_TEAM_SIZE = 2;

    /** For Hibernate only. */
    protected GroupTask() {}

    /** {@code maxScore} is optional; {@code weight} {@code null} means 1. */
    public GroupTask(
            String title,
            String description,
            Long teacherId,
            Long courseOfferingId,
            Instant deadline,
            Collection<Long> studentIds,
            BigDecimal maxScore,
            BigDecimal weight,
            Instant createdAt) {
        super(title, description, teacherId, courseOfferingId, deadline, maxScore, weight, createdAt);
        assignTo(studentIds);
    }

    @Override
    public TaskKind kind() {
        return TaskKind.GROUP;
    }

    @Override
    protected int minAssignees() {
        return MIN_TEAM_SIZE;
    }
}
