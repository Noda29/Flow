package app.flow.learning.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/**
 * A subject taught to one group by one teacher ("курс группы"). Group and subject are entities of this module, so
 * they are real associations; the teacher lives in identity and is referenced by id (the DB checks the role).
 *
 * <p>Not mapped: {@code teacher_role} (constant from the DB default) and {@code updated_at} (trigger).
 */
@Entity
@Table(name = "course_offerings")
public class CourseOffering {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // A course never moves to another group or subject; create a new course instead.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "group_id", nullable = false, updatable = false)
    private StudyGroup group;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "subject_id", nullable = false, updatable = false)
    private Subject subject;

    @Column(name = "teacher_id", nullable = false)
    private Long teacherId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected CourseOffering() {}

    public CourseOffering(StudyGroup group, Subject subject, Long teacherId, Instant createdAt) {
        this.group = Objects.requireNonNull(group, "group must not be null");
        this.subject = Objects.requireNonNull(subject, "subject must not be null");
        this.teacherId = requireTeacher(teacherId);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    /**
     * Hands the course to another teacher. In the database {@code ON UPDATE CASCADE} also moves every lesson of the
     * course to the new teacher, and the EXCLUDE constraint re-checks that the new teacher is free at those times.
     */
    public void reassignTo(Long newTeacherId) {
        this.teacherId = requireTeacher(newTeacherId);
    }

    public boolean isTaughtBy(Long userId) {
        return teacherId.equals(userId);
    }

    public Long getId() {
        return id;
    }

    public StudyGroup getGroup() {
        return group;
    }

    public Subject getSubject() {
        return subject;
    }

    public Long getTeacherId() {
        return teacherId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    private static Long requireTeacher(Long teacherId) {
        if (teacherId == null) {
            throw new IllegalArgumentException("teacherId must not be null");
        }
        return teacherId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof CourseOffering other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return CourseOffering.class.hashCode();
    }

    @Override
    public String toString() {
        return "CourseOffering{id=" + id + ", teacherId=" + teacherId + "}";
    }
}
