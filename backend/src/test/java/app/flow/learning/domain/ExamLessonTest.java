package app.flow.learning.domain;

import java.time.Duration;
import java.time.Instant;

class ExamLessonTest extends LessonContractTest<ExamLesson> {

    @Override
    protected ExamLesson create(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt) {
        return new ExamLesson(course, room, startsAt, endsAt, topic, createdAt);
    }

    @Override
    protected LessonType expectedType() {
        return LessonType.EXAM;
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
