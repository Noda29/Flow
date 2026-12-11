package app.flow.learning.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.DiscriminatorValue;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

/**
 * Contract every {@link Lesson} subtype must honour (Liskov substitution). Subtype tests only state what differs:
 * the type, whether it is graded and the maximum duration. All behaviour checks below run for each subtype.
 */
abstract class LessonContractTest<T extends Lesson> {

    static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    static final Instant START = Instant.parse("2026-05-20T04:00:00Z"); // 10:00 in Bishkek

    final StudyGroup group = TestIds.withId(new StudyGroup("D-23-2", NOW), 11L);
    final Subject subject = TestIds.withId(new Subject("Типографика", NOW), 22L);
    final CourseOffering course = TestIds.withId(new CourseOffering(group, subject, 33L, NOW), 44L);
    final Room room209 = TestIds.withId(new Room("209", 30, NOW), 55L);
    final Room room107 = TestIds.withId(new Room("107", 20, NOW), 66L);

    protected abstract T create(
            CourseOffering course, Room room, Instant startsAt, Instant endsAt, String topic, Instant createdAt);

    protected abstract LessonType expectedType();

    protected abstract boolean expectedGraded();

    protected abstract Duration expectedMaxDuration();

    T lasting(Duration duration) {
        return create(course, room209, START, START.plus(duration), "Тема", NOW);
    }

    T valid() {
        return lasting(Duration.ofMinutes(90));
    }

    // --- what each subtype answers for itself ------------------------------------------------------------------------

    @Test
    void should_returnOwnType_when_asked() {
        assertThat(valid().type()).isEqualTo(expectedType());
    }

    @Test
    void should_haveDiscriminatorEqualToTypeName_when_mapped() {
        DiscriminatorValue discriminator = valid().getClass().getAnnotation(DiscriminatorValue.class);

        assertThat(discriminator).isNotNull();
        assertThat(discriminator.value()).isEqualTo(expectedType().name());
    }

    @Test
    void should_reportGradedAsExpected_when_asked() {
        assertThat(valid().isGraded()).isEqualTo(expectedGraded());
    }

    @Test
    void should_acceptExactlyMaxDuration_when_created() {
        assertThat(lasting(expectedMaxDuration()).duration()).isEqualTo(expectedMaxDuration());
    }

    @Test
    void should_rejectLesson_when_longerThanMaxDuration() {
        assertThatThrownBy(() -> lasting(expectedMaxDuration().plusMinutes(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining(expectedType().name());
    }

    // --- common behaviour -------------------------------------------------------------------------------------------

    @Test
    void should_copyGroupAndTeacherFromCourse_when_created() {
        T lesson = valid();

        assertThat(lesson.getCourse()).isSameAs(course);
        assertThat(lesson.getGroupId()).isEqualTo(11L);
        assertThat(lesson.getTeacherId()).isEqualTo(33L);
    }

    @Test
    void should_keepSlotRoomAndTrimmedTopic_when_created() {
        T lesson = create(course, room209, START, START.plusSeconds(5400), "  Шрифтовые пары ", NOW);

        assertThat(lesson.getRoom()).isSameAs(room209);
        assertThat(lesson.getStartsAt()).isEqualTo(START);
        assertThat(lesson.getEndsAt()).isEqualTo(START.plusSeconds(5400));
        assertThat(lesson.getTopic()).isEqualTo("Шрифтовые пары");
        assertThat(lesson.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void should_rejectLesson_when_endNotAfterStart() {
        assertThatThrownBy(() -> create(course, room209, START, START, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("endsAt");
        assertThatThrownBy(() -> create(course, room209, START, START.minusSeconds(60), null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_acceptMinimumDuration_when_exactly30Minutes() {
        assertThat(lasting(Lesson.MIN_DURATION).duration()).isEqualTo(Duration.ofMinutes(30));
    }

    @Test
    void should_rejectLesson_when_shorterThan30Minutes() {
        assertThatThrownBy(() -> lasting(Duration.ofMinutes(29)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least");
    }

    @Test
    void should_rejectLesson_when_courseOrRoomMissing() {
        assertThatThrownBy(() -> create(null, room209, START, START.plusSeconds(3600), null, NOW))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> create(course, null, START, START.plusSeconds(3600), null, NOW))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void should_allowNoTopic_but_rejectBlankTopic() {
        assertThat(create(course, room209, START, START.plusSeconds(3600), null, NOW)
                        .getTopic())
                .isNull();
        assertThatThrownBy(() -> create(course, room209, START, START.plusSeconds(3600), "  ", NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_moveInTime_when_rescheduledValidly() {
        T lesson = valid();
        Instant newStart = START.plus(Duration.ofDays(1));

        lesson.reschedule(newStart, newStart.plus(Duration.ofHours(1)));

        assertThat(lesson.getStartsAt()).isEqualTo(newStart);
        assertThat(lesson.duration()).isEqualTo(Duration.ofHours(1));
    }

    @Test
    void should_keepOldSlot_when_rescheduleInvalid() {
        T lesson = valid();

        assertThatThrownBy(() -> lesson.reschedule(START, START.plus(Duration.ofMinutes(10))))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(lesson.getStartsAt()).isEqualTo(START);
        assertThat(lesson.duration()).isEqualTo(Duration.ofMinutes(90));
    }

    @Test
    void should_changeRoom_when_moved() {
        T lesson = valid();

        lesson.moveTo(room107);

        assertThat(lesson.getRoom()).isSameAs(room107);
        assertThatThrownBy(() -> lesson.moveTo(null)).isInstanceOf(NullPointerException.class);
        assertThat(lesson.getRoom()).isSameAs(room107);
    }

    @Test
    void should_setAndClearTopic_when_changed() {
        T lesson = valid();

        lesson.changeTopic("Новая тема");
        assertThat(lesson.getTopic()).isEqualTo("Новая тема");

        lesson.changeTopic(null);
        assertThat(lesson.getTopic()).isNull();
    }

    @Test
    void should_treatSlotAsHalfOpen_when_checkingOverlap() {
        T lesson = valid(); // 10:00–11:30

        assertThat(lesson.overlaps(START.plus(Duration.ofMinutes(60)), START.plus(Duration.ofMinutes(120))))
                .isTrue();
        assertThat(lesson.overlaps(START.plus(Duration.ofMinutes(90)), START.plus(Duration.ofMinutes(120))))
                .as("next lesson starting exactly at the end does not overlap")
                .isFalse();
        assertThat(lesson.overlaps(START.minus(Duration.ofMinutes(30)), START))
                .as("previous lesson ending exactly at the start does not overlap")
                .isFalse();
    }

    @Test
    void should_beEqualOnlyToItself_when_unsaved() {
        T lesson = valid();

        assertThat(lesson).isEqualTo(lesson).isNotEqualTo(valid());
    }
}
