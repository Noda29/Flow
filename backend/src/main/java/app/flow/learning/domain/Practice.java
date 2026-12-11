package app.flow.learning.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Duration;
import java.time.Instant;

/** Practical class (seminar, exercises). Not graded on its own: assessed work goes through lab works and exams. */
@Entity
@DiscriminatorValue("PRACTICE")
public class Practice extends Lesson {

    private static final Duration MAX_DURATION = Duration.ofHours(2);

    /** For Hibernate only. */
    protected Practice() {}

    public Practice(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt) {
        super(course, room, startsAt, endsAt, topic, createdAt);
    }

    @Override
    public LessonType type() {
        return LessonType.PRACTICE;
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
