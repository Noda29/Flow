package app.flow.learning.domain;

import java.time.Duration;
import java.time.Instant;

class LectureTest extends LessonContractTest<Lecture> {

    @Override
    protected Lecture create(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt) {
        return new Lecture(course, room, startsAt, endsAt, topic, createdAt);
    }

    @Override
    protected LessonType expectedType() {
        return LessonType.LECTURE;
    }

    @Override
    protected boolean expectedGraded() {
        return false;
    }

    @Override
    protected Duration expectedMaxDuration() {
        return Duration.ofHours(2);
    }
}
