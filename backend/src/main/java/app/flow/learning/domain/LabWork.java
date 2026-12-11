package app.flow.learning.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Duration;
import java.time.Instant;

/** Laboratory work: graded, may take a double slot. */
@Entity
@DiscriminatorValue("LAB_WORK")
public class LabWork extends Lesson {

    private static final Duration MAX_DURATION = Duration.ofHours(4);

    /** For Hibernate only. */
    protected LabWork() {}

    public LabWork(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt) {
        super(course, room, startsAt, endsAt, topic, createdAt);
    }

    @Override
    public LessonType type() {
        return LessonType.LAB_WORK;
    }

    @Override
    public boolean isGraded() {
        return true;
    }

    @Override
    protected Duration maxDuration() {
        return MAX_DURATION;
    }
}
