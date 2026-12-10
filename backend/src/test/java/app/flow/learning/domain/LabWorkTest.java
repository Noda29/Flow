package app.flow.learning.domain;

import java.time.Duration;
import java.time.Instant;

class LabWorkTest extends LessonContractTest<LabWork> {

    @Override
    protected LabWork create(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt) {
        return new LabWork(course, room, startsAt, endsAt, topic, createdAt);
    }

    @Override
    protected LessonType expectedType() {
        return LessonType.LAB_WORK;
    }

    @Override
    protected boolean expectedGraded() {
        return true;
    }

    @Override
    protected Duration expectedMaxDuration() {
        return Duration.ofHours(4);
    }
}
