package app.flow.tasks.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Instant;
import java.util.Collection;

/**
 * «Групповые»: team work set by a teacher within a course. A team has at least two students; each member still has
 * their own assignment and status, so the teacher sees who has handed in.
 */
@Entity
@DiscriminatorValue("GROUP")
public class GroupTask extends Task {

    static final int MIN_TEAM_SIZE = 2;

    /** For Hibernate only. */
    protected GroupTask() {}

    public GroupTask(
            String title,
            String description,
            Long teacherId,
            Long courseOfferingId,
            Instant deadline,
            Collection<Long> studentIds,
            Instant createdAt) {
        super(title, description, teacherId, courseOfferingId, deadline, createdAt);
        assignTo(studentIds);
    }

    @Override
    public TaskKind kind() {
        return TaskKind.GROUP;
    }

    @Override
    public boolean requiresReview() {
        return true;
    }

    @Override
    protected boolean belongsToCourse() {
        return true;
    }

    @Override
    protected int minAssignees() {
        return MIN_TEAM_SIZE;
    }
}
