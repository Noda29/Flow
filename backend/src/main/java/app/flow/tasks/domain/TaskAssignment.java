package app.flow.tasks.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * One student's copy of a task: the status lives here, for every kind of task. Created only by its {@link Task}
 * (aggregate root), which decides who may be assigned.
 *
 * <p>The database trigger re-checks every status change with the same matrix and writes the history. Hibernate writes
 * only the final value at flush, so <b>persist after every single transition</b> (the service uses
 * {@code saveAndFlush}): two steps flushed as one UPDATE look like a skipped step and are rejected. Not mapped:
 * {@code student_role} (constant from the DB default) and {@code updated_at} (trigger).
 */
@Entity
@Table(name = "task_assignments")
public class TaskAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "task_id", nullable = false, updatable = false)
    private Task task;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private TaskStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected TaskAssignment() {}

    TaskAssignment(Task task, Long studentId, Instant createdAt) {
        this.task = Objects.requireNonNull(task, "task must not be null");
        this.studentId = Objects.requireNonNull(studentId, "studentId must not be null");
        this.status = TaskStatus.TODO;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    /** One step along the main path: «Взять в работу», «Сдать на проверку» / «Готово», «Принять». */
    public TaskStatus advance() {
        status = status.next(task.requiresReview());
        return status;
    }

    /** Any allowed move, e.g. sending submitted work back ({@code SUBMITTED → IN_PROGRESS}). */
    public TaskStatus moveTo(TaskStatus target) {
        status = status.transitionTo(target, task.requiresReview());
        return status;
    }

    public boolean isDone() {
        return status.isFinal();
    }

    public Long getId() {
        return id;
    }

    public Task getTask() {
        return task;
    }

    public Long getStudentId() {
        return studentId;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof TaskAssignment other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return TaskAssignment.class.hashCode();
    }

    @Override
    public String toString() {
        return "TaskAssignment{id=" + id + ", studentId=" + studentId + ", status=" + status + "}";
    }
}
