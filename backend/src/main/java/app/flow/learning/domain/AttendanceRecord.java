package app.flow.learning.domain;

import static app.flow.shared.domain.Texts.requireText;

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
 * Attendance of one student at one lesson ("Посещаемость"). There is at most one record per (lesson, student)
 * ({@code UNIQUE} in V20): marking again calls {@link #remark}, so a repeated request changes nothing.
 *
 * <p>Invariants: only the teacher of the lesson's course marks, and only a lesson that has already started. That the
 * student belongs to the lesson's group is checked by the application service (students live in identity).
 *
 * <p>The student and the marker live in identity and are referenced by id. Not mapped: {@code student_role} (constant
 * from the DB default, used only by the role-checking FK) and {@code updated_at} (trigger).
 */
@Entity
@Table(name = "attendance_records")
public class AttendanceRecord {

    static final int NOTE_MAX_LENGTH = 300;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lesson_id", nullable = false, updatable = false)
    private Lesson lesson;

    @Column(name = "student_id", nullable = false, updatable = false)
    private Long studentId;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 10)
    private AttendanceStatus status;

    @Column(name = "note", length = NOTE_MAX_LENGTH)
    private String note;

    @Column(name = "marked_by", nullable = false)
    private Long markedBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected AttendanceRecord() {}

    /**
     * @param note optional comment ("справка", "опоздал на 15 минут"); blank means none
     * @param markedBy must be the teacher of the lesson's course
     */
    public AttendanceRecord(
            Lesson lesson, Long studentId, AttendanceStatus status, String note, Long markedBy, Instant now) {
        this.lesson = Objects.requireNonNull(lesson, "lesson must not be null");
        this.studentId = Objects.requireNonNull(studentId, "studentId must not be null");
        this.createdAt = Objects.requireNonNull(now, "now must not be null");
        apply(status, note, markedBy, now);
    }

    /** Changes the mark (e.g. a certificate turned an absence into an excused one). */
    public void remark(AttendanceStatus newStatus, String newNote, Long markedBy, Instant now) {
        apply(newStatus, newNote, markedBy, now);
    }

    public boolean isFor(Long student) {
        return studentId.equals(student);
    }

    private void apply(AttendanceStatus newStatus, String newNote, Long marker, Instant now) {
        if (marker == null || !lesson.getCourse().isTaughtBy(marker)) {
            throw new IllegalArgumentException("Отмечать посещаемость может только преподаватель курса");
        }
        if (!lesson.hasStartedBy(Objects.requireNonNull(now, "now must not be null"))) {
            throw new IllegalArgumentException("Занятие ещё не началось: посещаемость отмечается после его начала");
        }
        this.status = Objects.requireNonNull(newStatus, "status must not be null");
        this.note = newNote == null || newNote.isBlank() ? null : requireText(newNote, "note", NOTE_MAX_LENGTH);
        this.markedBy = marker;
    }

    public Long getId() {
        return id;
    }

    public Lesson getLesson() {
        return lesson;
    }

    public Long getStudentId() {
        return studentId;
    }

    public AttendanceStatus getStatus() {
        return status;
    }

    public String getNote() {
        return note;
    }

    public Long getMarkedBy() {
        return markedBy;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof AttendanceRecord other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return AttendanceRecord.class.hashCode();
    }

    @Override
    public String toString() {
        return "AttendanceRecord{id=" + id + ", studentId=" + studentId + ", status=" + status + "}";
    }
}
