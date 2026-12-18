package app.flow.learning.domain;

import static app.flow.learning.domain.TestIds.withId;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class AttendanceRecordTest {

    private static final Instant LESSON_START = Instant.parse("2026-12-14T03:00:00Z");
    private static final Instant AFTER_START = LESSON_START.plus(Duration.ofMinutes(10));
    private static final long TEACHER = 3L;
    private static final long STUDENT = 20L;

    private final CourseOffering course = withId(
            new CourseOffering(
                    new StudyGroup("D-23-2", LESSON_START),
                    new Subject("Базы данных", LESSON_START),
                    TEACHER,
                    LESSON_START),
            10L);
    private final Lesson lesson = withId(
            new Lecture(
                    course,
                    new Room("101", 30, LESSON_START),
                    LESSON_START,
                    LESSON_START.plus(Duration.ofMinutes(80)),
                    null,
                    LESSON_START),
            55L);

    @Test
    void should_keepAllFields_when_markedByCourseTeacher() {
        AttendanceRecord record =
                new AttendanceRecord(lesson, STUDENT, AttendanceStatus.LATE, "  на 10 минут  ", TEACHER, AFTER_START);

        assertThat(record.getLesson()).isSameAs(lesson);
        assertThat(record.getStudentId()).isEqualTo(STUDENT);
        assertThat(record.getStatus()).isEqualTo(AttendanceStatus.LATE);
        assertThat(record.getNote()).isEqualTo("на 10 минут");
        assertThat(record.getMarkedBy()).isEqualTo(TEACHER);
        assertThat(record.getCreatedAt()).isEqualTo(AFTER_START);
        assertThat(record.isFor(STUDENT)).isTrue();
        assertThat(record.isFor(21L)).isFalse();
    }

    @Test
    void should_storeNoNote_when_noteBlank() {
        AttendanceRecord record =
                new AttendanceRecord(lesson, STUDENT, AttendanceStatus.PRESENT, "   ", TEACHER, AFTER_START);

        assertThat(record.getNote()).isNull();
    }

    @Test
    void should_allowMarking_when_lessonStartsRightNow() {
        AttendanceRecord record =
                new AttendanceRecord(lesson, STUDENT, AttendanceStatus.PRESENT, null, TEACHER, LESSON_START);

        assertThat(record.getStatus()).isEqualTo(AttendanceStatus.PRESENT);
    }

    @Test
    void should_reject_when_lessonHasNotStarted() {
        Instant before = LESSON_START.minusSeconds(1);

        assertThatThrownBy(() -> new AttendanceRecord(lesson, STUDENT, AttendanceStatus.PRESENT, null, TEACHER, before))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ещё не началось");
    }

    @Test
    void should_reject_when_markerIsNotCourseTeacher() {
        assertThatThrownBy(
                        () -> new AttendanceRecord(lesson, STUDENT, AttendanceStatus.PRESENT, null, 99L, AFTER_START))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("преподаватель курса");
        assertThatThrownBy(
                        () -> new AttendanceRecord(lesson, STUDENT, AttendanceStatus.PRESENT, null, null, AFTER_START))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_reject_when_requiredFieldMissing() {
        assertThatThrownBy(() -> new AttendanceRecord(lesson, STUDENT, null, null, TEACHER, AFTER_START))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(
                        () -> new AttendanceRecord(lesson, null, AttendanceStatus.PRESENT, null, TEACHER, AFTER_START))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(
                        () -> new AttendanceRecord(null, STUDENT, AttendanceStatus.PRESENT, null, TEACHER, AFTER_START))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void should_reject_when_noteTooLong() {
        String note = "x".repeat(AttendanceRecord.NOTE_MAX_LENGTH + 1);

        assertThatThrownBy(() ->
                        new AttendanceRecord(lesson, STUDENT, AttendanceStatus.ABSENT, note, TEACHER, AFTER_START))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_replaceStatusAndNote_when_remarked() {
        AttendanceRecord record =
                new AttendanceRecord(lesson, STUDENT, AttendanceStatus.ABSENT, "не пришёл", TEACHER, AFTER_START);

        record.remark(AttendanceStatus.EXCUSED, "справка", TEACHER, AFTER_START.plusSeconds(3600));

        assertThat(record.getStatus()).isEqualTo(AttendanceStatus.EXCUSED);
        assertThat(record.getNote()).isEqualTo("справка");
        assertThat(record.getCreatedAt()).isEqualTo(AFTER_START);
    }

    @Test
    void should_clearNote_when_remarkedWithoutNote() {
        AttendanceRecord record =
                new AttendanceRecord(lesson, STUDENT, AttendanceStatus.LATE, "на 5 минут", TEACHER, AFTER_START);

        record.remark(AttendanceStatus.PRESENT, null, TEACHER, AFTER_START);

        assertThat(record.getNote()).isNull();
    }

    @Test
    void should_keepOldMark_when_remarkRejected() {
        AttendanceRecord record =
                new AttendanceRecord(lesson, STUDENT, AttendanceStatus.ABSENT, null, TEACHER, AFTER_START);

        assertThatThrownBy(() -> record.remark(AttendanceStatus.PRESENT, null, 99L, AFTER_START))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(record.getStatus()).isEqualTo(AttendanceStatus.ABSENT);
    }

    @Test
    void should_followCourseTeacher_when_courseReassigned() {
        AttendanceRecord record =
                new AttendanceRecord(lesson, STUDENT, AttendanceStatus.ABSENT, null, TEACHER, AFTER_START);
        course.reassignTo(4L);

        record.remark(AttendanceStatus.PRESENT, null, 4L, AFTER_START);

        assertThat(record.getMarkedBy()).isEqualTo(4L);
    }
}
