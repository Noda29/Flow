package app.flow.learning.application;

import app.flow.learning.domain.LessonType;
import java.time.Instant;

public record CreateLessonCommand(
        Long courseId, Long roomId, LessonType type, Instant startsAt, Instant endsAt, String topic) {}
