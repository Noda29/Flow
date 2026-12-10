package app.flow.learning.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class LessonFactoryTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant START = Instant.parse("2026-05-20T04:00:00Z");

    private final LessonFactory factory = new LessonFactory();
    private final CourseOffering course =
            new CourseOffering(new StudyGroup("D-23-2", NOW), new Subject("UX-UI", NOW), 3L, NOW);
    private final Room room = new Room("209", 30, NOW);

    @ParameterizedTest
    @EnumSource(LessonType.class)
    void should_createSubtypeOfRequestedType_when_typeRegistered(LessonType type) {
        Lesson lesson = factory.create(type, course, room, START, START.plus(Duration.ofHours(1)), null, NOW);

        assertThat(lesson.type()).isEqualTo(type);
    }

    @Test
    void should_applySubtypeRules_when_creating() {
        // 3 hours is fine for a lab work but too long for a lecture.
        Instant end = START.plus(Duration.ofHours(3));

        assertThat(factory.create(LessonType.LAB_WORK, course, room, START, end, null, NOW))
                .isInstanceOf(LabWork.class);
        assertThatThrownBy(() -> factory.create(LessonType.LECTURE, course, room, START, end, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_rejectNullType_when_creating() {
        assertThatThrownBy(() -> factory.create(null, course, room, START, START.plusSeconds(3600), null, NOW))
                .isInstanceOf(NullPointerException.class);
    }
}
