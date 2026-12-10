package app.flow.learning.domain;

import java.time.Instant;
import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

/**
 * Factory: creates the {@link Lesson} subtype for a {@link LessonType}. One registration per type, so services never
 * switch on the type; a new kind of lesson is a new subclass plus one line here.
 */
public class LessonFactory {

    @FunctionalInterface
    private interface Creator {
        Lesson create(CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant now);
    }

    private final Map<LessonType, Creator> creators = new EnumMap<>(LessonType.class);

    public LessonFactory() {
        creators.put(LessonType.LECTURE, Lecture::new);
        creators.put(LessonType.PRACTICE, Practice::new);
        creators.put(LessonType.LAB_WORK, LabWork::new);
        creators.put(LessonType.EXAM, ExamLesson::new);
    }

    public Lesson create(
            LessonType type,
            CourseOffering course,
            Room room,
            Instant startsAt,
            Instant endsAt,
            String topic,
            Instant createdAt) {
        Objects.requireNonNull(type, "type must not be null");
        Creator creator = creators.get(type);
        if (creator == null) {
            throw new IllegalStateException("No creator registered for lesson type " + type);
        }
        return creator.create(course, room, startsAt, endsAt, topic, createdAt);
    }
}
