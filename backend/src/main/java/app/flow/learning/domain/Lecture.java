package app.flow.learning.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Duration;
import java.time.Instant;

/** Lecture: theory for the whole group, not graded. */
@Entity
@DiscriminatorValue("LECTURE")
public class Lecture extends Lesson {

    private static final Duration MAX_DURATION = Duration.ofHours(2);

    /** For Hibernate only. */
    protected Lecture() {}

    public Lecture(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt) {
        super(course, room, startsAt, endsAt, topic, createdAt);
    }

    @Override
    public LessonType type() {
        return LessonType.LECTURE;
    }

    @Override
    public boolean isGraded() {
        return false;
    }

    @Override
    protected Duration maxDuration() {
        return MAX_DURATION;
    }
}
