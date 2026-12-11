package app.flow.learning.domain;

import jakarta.persistence.DiscriminatorValue;
import jakarta.persistence.Entity;
import java.time.Duration;
import java.time.Instant;

/** Exam: graded, the longest slot. */
@Entity
@DiscriminatorValue("EXAM")
public class ExamLesson extends Lesson {

    private static final Duration MAX_DURATION = Duration.ofHours(4);

    /** For Hibernate only. */
    protected ExamLesson() {}

    public ExamLesson(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt) {
        super(course, room, startsAt, endsAt, topic, createdAt);
    }

    @Override
    public LessonType type() {
        return LessonType.EXAM;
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
