package app.flow.learning.domain;

import java.time.Duration;
import java.time.Instant;

class PracticeTest extends LessonContractTest<Practice> {

    @Override
    protected Practice create(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt) {
        return new Practice(course, room, startsAt, endsAt, topic, createdAt);
    }

    @Override
    protected LessonType expectedType() {
        return LessonType.PRACTICE;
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
