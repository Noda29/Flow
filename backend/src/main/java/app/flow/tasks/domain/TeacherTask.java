package app.flow.tasks.domain;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Instant;
import java.util.Collection;

/**
 * «От преподавателя»: individual work set by a teacher within a course; every student hands in their own result and
 * the teacher reviews it. Optionally grades a lesson (lab, exam) of the same course — this is how graded lessons get
 * their marks without a second grades table. The database checks that the lesson belongs to the course.
 */
@Entity
@DiscriminatorValue("TEACHER")
public class TeacherTask extends Task {

    @Column(name = "lesson_id", updatable = false)
    private Long lessonId;

    /** For Hibernate only. */
    protected TeacherTask() {}

    /** {@code lessonId} is optional: pass {@code null} for homework that does not grade a lesson. */
    public TeacherTask(
            String title,
            String description,
            Long teacherId,
            Long courseOfferingId,
            Long lessonId,
            Instant deadline,
            Collection<Long> studentIds,
            Instant createdAt) {
        super(title, description, teacherId, courseOfferingId, deadline, createdAt);
        this.lessonId = lessonId;
        assignTo(studentIds);
    }

    @Override
    public TaskKind kind() {
        return TaskKind.TEACHER;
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
        return 1;
    }

    public boolean gradesLesson() {
        return lessonId != null;
    }

    public Long getLessonId() {
        return lessonId;
    }
}
