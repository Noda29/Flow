package app.flow.tasks.domain;

import static app.flow.shared.domain.Texts.optionalText;
import static app.flow.shared.domain.Texts.requireText;

import app.flow.tasks.domain.grading.GradedWork;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * A task and its assignments (aggregate root). All kinds share the {@code tasks} table ({@code SINGLE_TABLE}); the
 * {@code kind} column selects the subclass.
 *
 * <p>Subtypes answer what differs by kind: {@link #kind()}, {@link #requiresReview()}, whether the task belongs to a
 * course with a deadline, and how many students it needs. The checks themselves are written once here (Template
 * Method). Author, course and lesson live in other modules, so they are referenced by id; the database keeps them
 * valid (FKs in V5, including the author's role).
 *
 * <p>Not mapped: {@code author_role} (generated column) and {@code updated_at} (trigger).
 */
@Entity
@Table(name = "tasks")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "kind", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class Task {

    static final int TITLE_MAX_LENGTH = 200;
    static final int DESCRIPTION_MAX_LENGTH = 4000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "title", nullable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Column(name = "description", length = DESCRIPTION_MAX_LENGTH)
    private String description;

    @Column(name = "author_id", nullable = false, updatable = false)
    private Long authorId;

    @Column(name = "course_offering_id", updatable = false)
    private Long courseOfferingId;

    @Column(name = "deadline")
    private Instant deadline;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    // Saved and deleted together with the task: an assignment never lives without its task.
    @OneToMany(mappedBy = "task", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id")
    private List<TaskAssignment> assignments;

    /** For Hibernate only. */
    protected Task() {}

    protected Task(
            String title,
            String description,
            Long authorId,
            Long courseOfferingId,
            Instant deadline,
            Instant createdAt) {
        this.title = requireText(title, "title", TITLE_MAX_LENGTH);
        this.description = optionalText(description, "description", DESCRIPTION_MAX_LENGTH);
        this.authorId = Objects.requireNonNull(authorId, "authorId must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        if (belongsToCourse() && courseOfferingId == null) {
            throw new IllegalArgumentException("courseOfferingId is required for a " + kind() + " task");
        }
        this.courseOfferingId = courseOfferingId;
        this.deadline = requireValidDeadline(deadline);
        this.assignments = new ArrayList<>();
    }

    /** Kind of task; equals the discriminator value. */
    public abstract TaskKind kind();

    /** Whether a teacher checks the work ({@code IN_PROGRESS → SUBMITTED → DONE}) or the student just finishes it. */
    public abstract boolean requiresReview();

    /**
     * Whether the task is set within a course (by its teacher) and therefore must have a course and a deadline.
     *
     * <p>Called from the constructor, before the subtype's own fields exist: implementations (and {@link #kind()})
     * must return constants and never read subtype state.
     */
    public abstract boolean belongsToCourse();

    /** Whether accepted work receives a score. */
    public abstract boolean isGraded();

    /** Throws {@link IllegalArgumentException} unless {@code score} is a valid score for this task. */
    abstract void requireValidScore(BigDecimal score);

    /** The scored work as grading strategies see it. Only called for assignments that have a score. */
    abstract GradedWork toGradedWork(BigDecimal score);

    /** Fewest students the task can be assigned to. Same constructor caveat as {@link #belongsToCourse()}. */
    protected abstract int minAssignees();

    /** Creates one assignment per student. Called once, from the subtype's constructor. */
    protected final void assignTo(Collection<Long> studentIds) {
        Objects.requireNonNull(studentIds, "studentIds must not be null");
        // Not studentIds.contains(null): immutable lists (List.of) throw NullPointerException on that call.
        if (studentIds.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("studentIds must not contain null");
        }
        Set<Long> unique = new HashSet<>(studentIds);
        if (unique.size() != studentIds.size()) {
            throw new IllegalArgumentException("studentIds must not contain duplicates");
        }
        if (unique.size() < minAssignees()) {
            throw new IllegalArgumentException(
                    "a " + kind() + " task needs at least " + minAssignees() + " student(s)");
        }
        for (Long studentId : studentIds) {
            assignments.add(new TaskAssignment(this, studentId, createdAt));
        }
    }

    public void rename(String newTitle) {
        this.title = requireText(newTitle, "title", TITLE_MAX_LENGTH);
    }

    /** Pass {@code null} to clear the description. */
    public void describe(String newDescription) {
        this.description = optionalText(newDescription, "description", DESCRIPTION_MAX_LENGTH);
    }

    /** Pass {@code null} to remove the deadline (only where the kind allows it). */
    public void changeDeadline(Instant newDeadline) {
        this.deadline = requireValidDeadline(newDeadline);
    }

    public boolean isAuthoredBy(Long userId) {
        return authorId.equals(userId);
    }

    public Optional<TaskAssignment> findAssignment(Long studentId) {
        return assignments.stream()
                .filter(a -> a.getStudentId().equals(studentId))
                .findFirst();
    }

    public boolean isOverdueAt(Instant moment) {
        return deadline != null && moment.isAfter(deadline);
    }

    // Template Method: the rule is common, whether the deadline is required comes from the subtype.
    private Instant requireValidDeadline(Instant value) {
        if (value == null) {
            if (belongsToCourse()) {
                throw new IllegalArgumentException("deadline is required for a " + kind() + " task");
            }
            return null;
        }
        if (!value.isAfter(createdAt)) {
            throw new IllegalArgumentException("deadline must be after the task was created");
        }
        return value;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public Long getCourseOfferingId() {
        return courseOfferingId;
    }

    /** Maximum score, or {@code null} when the task is not graded. */
    public BigDecimal getMaxScore() {
        return null;
    }

    /** The lesson this task grades, or {@code null}. */
    public Long getLessonId() {
        return null;
    }

    public Instant getDeadline() {
        return deadline;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public List<TaskAssignment> getAssignments() {
        return List.copyOf(assignments);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Task other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Task.class.hashCode();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id + ", title=" + title + "}";
    }
}
