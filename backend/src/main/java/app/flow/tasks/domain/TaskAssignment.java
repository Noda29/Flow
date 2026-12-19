package app.flow.tasks.domain;

import app.flow.tasks.domain.grading.GradedWork;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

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

    @Column(name = "score", precision = 6, scale = 2)
    private BigDecimal score;

    @Column(name = "submission_link", length = Submission.MAX_LINK_LENGTH)
    private String submissionLink;

    @Column(name = "submission_comment", length = Submission.MAX_COMMENT_LENGTH)
    private String submissionComment;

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

    // --- actions of the people involved; the service checks who is calling --------------------------------------

    /**
     * The student's own step: «Взять в работу», then «Сдать на проверку» (or «Готово» for a personal task). Work that
     * is waiting for review or already done cannot be moved by the student.
     */
    public TaskStatus advanceByStudent() {
        return advanceByStudent(Submission.NONE);
    }

    /**
     * The same step, handing in a link and a comment with «Сдать на проверку». They can only go with that step: there
     * is nobody to read them when the student merely takes the task or finishes a personal one. Submitting again after
     * the work was sent back replaces the previous submission.
     */
    public TaskStatus advanceByStudent(Submission submission) {
        Objects.requireNonNull(submission, "submission must not be null");
        if (status == TaskStatus.SUBMITTED) {
            throw new IllegalStatusTransitionException(status, TaskStatus.DONE);
        }
        boolean handingIn = status.next(task.requiresReview()) == TaskStatus.SUBMITTED;
        if (!submission.isEmpty() && !handingIn) {
            throw new IllegalArgumentException("Ссылку и комментарий можно приложить только при сдаче на проверку");
        }
        TaskStatus next = advance();
        if (handingIn) {
            submissionLink = submission.link();
            submissionComment = submission.comment();
        }
        return next;
    }

    /** The reviewer accepts submitted work. */
    public TaskStatus accept() {
        requireSubmitted(TaskStatus.DONE);
        return moveTo(TaskStatus.DONE);
    }

    /** The reviewer sends submitted work back for rework. */
    public TaskStatus sendBack() {
        requireSubmitted(TaskStatus.IN_PROGRESS);
        return moveTo(TaskStatus.IN_PROGRESS);
    }

    /** Scores accepted work; may be called again to correct the score. */
    public void grade(BigDecimal newScore) {
        if (!isDone()) {
            throw new IllegalStateException("Оценку можно поставить только принятой работе");
        }
        task.requireValidScore(newScore);
        this.score = newScore;
    }

    /** The scored work for grading strategies, or empty while there is no score. */
    public Optional<GradedWork> gradedWork() {
        return score == null ? Optional.empty() : Optional.of(task.toGradedWork(score));
    }

    public boolean isDone() {
        return status.isFinal();
    }

    private void requireSubmitted(TaskStatus target) {
        if (status != TaskStatus.SUBMITTED) {
            throw new IllegalStatusTransitionException(status, target);
        }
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

    public BigDecimal getScore() {
        return score;
    }

    /** The last thing handed in for review; {@link Submission#NONE} if nothing was attached. */
    public Submission getSubmission() {
        return new Submission(submissionLink, submissionComment);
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
