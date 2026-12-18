package app.flow.learning.domain;

import static app.flow.shared.domain.Texts.optionalText;

import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.DiscriminatorType;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * One concrete lesson in the timetable. All kinds share the {@code lessons} table ({@code SINGLE_TABLE}); the
 * {@code lesson_type} column selects the subclass.
 *
 * <p>Subtypes answer the questions that differ by kind ({@link #type()}, {@link #isGraded()},
 * {@link #maxDuration()}); the time-slot rule itself is written once here (Template Method).
 *
 * <p>{@code groupId}/{@code teacherId} are copies of the course's values needed by the EXCLUDE constraints. They are
 * written once on insert; afterwards the database keeps them in sync via {@code ON UPDATE CASCADE}, so Java never
 * updates them. Not mapped: {@code period} (generated column) and {@code updated_at} (trigger).
 */
@Entity
@Table(name = "lessons")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "lesson_type", discriminatorType = DiscriminatorType.STRING, length = 20)
public abstract class Lesson {

    /** Shortest slot in the college timetable (the mock-up has 30-minute lessons). */
    public static final Duration MIN_DURATION = Duration.ofMinutes(30);

    static final int TOPIC_MAX_LENGTH = 200;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "course_offering_id", nullable = false, updatable = false)
    private CourseOffering course;

    @Column(name = "group_id", nullable = false, updatable = false)
    private Long groupId;

    @Column(name = "teacher_id", nullable = false, updatable = false)
    private Long teacherId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(name = "topic", length = TOPIC_MAX_LENGTH)
    private String topic;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected Lesson() {}

    protected Lesson(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt) {
        this.course = Objects.requireNonNull(course, "course must not be null");
        this.groupId = course.getGroup().getId();
        this.teacherId = course.getTeacherId();
        this.room = Objects.requireNonNull(room, "room must not be null");
        requireValidSlot(startsAt, endsAt);
        this.startsAt = startsAt;
        this.endsAt = endsAt;
        this.topic = optionalText(topic, "topic", TOPIC_MAX_LENGTH);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    /** Kind of lesson; equals the discriminator value. */
    public abstract LessonType type();

    /** Whether students receive a grade for this lesson (used by grading strategies). */
    public abstract boolean isGraded();

    /**
     * Longest allowed duration for this kind of lesson.
     *
     * <p>Called from the constructor, before the subtype's own fields exist: implementations (and {@link #type()})
     * must return constants and never read subtype state.
     */
    protected abstract Duration maxDuration();

    /** Moves the lesson in time. Overlaps with other lessons are rejected by the database (EXCLUDE). */
    public void reschedule(Instant newStartsAt, Instant newEndsAt) {
        requireValidSlot(newStartsAt, newEndsAt);
        this.startsAt = newStartsAt;
        this.endsAt = newEndsAt;
    }

    public void moveTo(Room newRoom) {
        this.room = Objects.requireNonNull(newRoom, "room must not be null");
    }

    /** Pass {@code null} to clear the topic. */
    public void changeTopic(String newTopic) {
        this.topic = optionalText(newTopic, "topic", TOPIC_MAX_LENGTH);
    }

    /** Whether the lesson has begun at {@code now} (attendance can be marked from the first minute). */
    public boolean hasStartedBy(Instant now) {
        return !startsAt.isAfter(now);
    }

    public Duration duration() {
        return Duration.between(startsAt, endsAt);
    }

    /** Half-open interval check, the same semantics as the {@code tstzrange '[)'} column in the database. */
    public boolean overlaps(Instant from, Instant to) {
        return startsAt.isBefore(to) && from.isBefore(endsAt);
    }

    // Template Method: the rule is common, the limit comes from the subtype.
    private void requireValidSlot(Instant start, Instant end) {
        Objects.requireNonNull(start, "startsAt must not be null");
        Objects.requireNonNull(end, "endsAt must not be null");
        if (!end.isAfter(start)) {
            throw new IllegalArgumentException("endsAt must be after startsAt");
        }
        Duration length = Duration.between(start, end);
        if (length.compareTo(MIN_DURATION) < 0) {
            throw new IllegalArgumentException("lesson must last at least " + MIN_DURATION.toMinutes() + " minutes");
        }
        if (length.compareTo(maxDuration()) > 0) {
            throw new IllegalArgumentException(
                    type() + " must last at most " + maxDuration().toMinutes() + " minutes");
        }
    }

    public Long getId() {
        return id;
    }

    public CourseOffering getCourse() {
        return course;
    }

    public Long getGroupId() {
        return groupId;
    }

    public Long getTeacherId() {
        return teacherId;
    }

    public Room getRoom() {
        return room;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public String getTopic() {
        return topic;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Lesson other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Lesson.class.hashCode();
    }

    @Override
    public String toString() {
        return getClass().getSimpleName() + "{id=" + id + ", startsAt=" + startsAt + "}";
    }
}
