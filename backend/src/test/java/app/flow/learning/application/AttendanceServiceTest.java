package app.flow.learning.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.AttendanceViews.CourseSheet;
import app.flow.learning.application.AttendanceViews.LessonSheet;
import app.flow.learning.application.AttendanceViews.MyAttendance;
import app.flow.learning.application.schedule.CourseAccessGuard;
import app.flow.learning.domain.AttendanceRecord;
import app.flow.learning.domain.AttendanceRepository;
import app.flow.learning.domain.AttendanceStatus;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lecture;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.Room;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.Subject;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

/**
 * Course 10 "Базы данных" is taught by teacher 3 to group 7 (students 20 "Борисов" and 21 "Асанова"); lesson 55
 * started an hour before NOW.
 */
class AttendanceServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-14T05:00:00Z");
    private static final long TEACHER = 3L;
    private static final long GROUP = 7L;
    private static final long COURSE = 10L;
    private static final long LESSON = 55L;
    private static final long BORISOV = 20L;
    private static final long ASANOVA = 21L;

    private final AttendanceRepository attendance = mock(AttendanceRepository.class);
    private final LessonRepository lessons = mock(LessonRepository.class);
    private final CourseOfferingRepository courses = mock(CourseOfferingRepository.class);
    private final CourseAccessGuard access = mock(CourseAccessGuard.class);
    private final StaffDirectory staff = mock(StaffDirectory.class);
    private final AttendanceService service =
            new AttendanceService(attendance, lessons, courses, access, staff, Clock.fixed(NOW, ZoneOffset.UTC));

    private final StudyGroup group = withId(new StudyGroup("D-23-2", NOW), GROUP);
    private final CourseOffering course =
            withId(new CourseOffering(group, new Subject("Базы данных", NOW), TEACHER, NOW), COURSE);
    private final Room room = new Room("101", 30, NOW);
    private final Lesson lesson = withId(lectureAt(NOW.minus(Duration.ofHours(1))), LESSON);

    private final UserView teacher = new UserView(TEACHER, "t@flow.kg", "Шамилова Аяна", Role.TEACHER, null);
    private final UserView student = new UserView(BORISOV, "s@flow.kg", "Борисов Иван", Role.STUDENT, GROUP);
    private final List<AttendanceRecord> stored = new ArrayList<>();

    @BeforeEach
    void setUp() {
        when(lessons.findById(LESSON)).thenReturn(Optional.of(lesson));
        when(courses.findById(COURSE)).thenReturn(Optional.of(course));
        when(staff.user(TEACHER)).thenReturn(teacher);
        when(staff.user(BORISOV)).thenReturn(student);
        when(staff.studentIdsOfGroup(GROUP)).thenReturn(List.of(BORISOV, ASANOVA));
        when(staff.namesOf(any())).thenReturn(Map.of(BORISOV, "Борисов Иван", ASANOVA, "Асанова Айгерим"));
        when(attendance.findByLessonId(LESSON)).thenAnswer(inv -> List.copyOf(stored));
        when(attendance.saveAllAndFlush(anyList())).thenAnswer(inv -> {
            List<AttendanceRecord> created = inv.getArgument(0);
            stored.addAll(created);
            return created;
        });
    }

    // --- lesson sheet -----------------------------------------------------------------------------------------------

    @Test
    void should_listWholeGroupAlphabeticallyWithEmptyMarks_when_nothingMarked() {
        LessonSheet sheet = service.lessonSheet(TEACHER, LESSON);

        verify(access).requireGroupRecordsReader(teacher, course);
        assertThat(sheet.subjectName()).isEqualTo("Базы данных");
        assertThat(sheet.groupCode()).isEqualTo("D-23-2");
        assertThat(sheet.students())
                .extracting(m -> m.fullName(), m -> m.status())
                .containsExactly(tuple("Асанова Айгерим", null), tuple("Борисов Иван", null));
    }

    @Test
    void should_keepFormerStudent_when_markedBeforeLeavingGroup() {
        stored.add(new AttendanceRecord(lesson, 99L, AttendanceStatus.PRESENT, null, TEACHER, NOW));
        when(staff.namesOf(any()))
                .thenReturn(Map.of(BORISOV, "Борисов Иван", ASANOVA, "Асанова Айгерим", 99L, "Ушёл Ушедший"));

        LessonSheet sheet = service.lessonSheet(TEACHER, LESSON);

        assertThat(sheet.students()).extracting(m -> m.studentId()).containsExactly(ASANOVA, BORISOV, 99L);
    }

    @Test
    void should_return404BeforeAccessCheck_when_lessonUnknown() {
        when(lessons.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.lessonSheet(TEACHER, 1L)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(access);
    }

    @Test
    void should_return403_when_viewerMayNotSeeGroup() {
        doThrow(new ForbiddenException("нет")).when(access).requireGroupRecordsReader(student, course);

        assertThatThrownBy(() -> service.lessonSheet(BORISOV, LESSON)).isInstanceOf(ForbiddenException.class);
        verify(attendance, never()).findByLessonId(any());
    }

    // --- marking ----------------------------------------------------------------------------------------------------

    @Test
    void should_createMarks_when_firstMarked() {
        LessonSheet sheet = service.mark(
                TEACHER,
                LESSON,
                List.of(
                        new AttendanceMarkCommand(BORISOV, AttendanceStatus.LATE, "на 10 минут"),
                        new AttendanceMarkCommand(ASANOVA, AttendanceStatus.PRESENT, null)));

        verify(access).requireTeacher(TEACHER, course);
        assertThat(stored).hasSize(2);
        assertThat(sheet.students())
                .extracting(m -> m.studentId(), m -> m.status(), m -> m.note())
                .containsExactly(
                        tuple(ASANOVA, AttendanceStatus.PRESENT, null),
                        tuple(BORISOV, AttendanceStatus.LATE, "на 10 минут"));
    }

    @Test
    void should_updateInsteadOfInsert_when_studentAlreadyMarked() {
        AttendanceRecord absent = new AttendanceRecord(lesson, BORISOV, AttendanceStatus.ABSENT, null, TEACHER, NOW);
        stored.add(absent);

        service.mark(TEACHER, LESSON, List.of(new AttendanceMarkCommand(BORISOV, AttendanceStatus.EXCUSED, "справка")));

        ArgumentCaptor<List<AttendanceRecord>> created = captor();
        verify(attendance).saveAllAndFlush(created.capture());
        assertThat(created.getValue()).isEmpty();
        assertThat(stored).singleElement().isSameAs(absent);
        assertThat(absent.getStatus()).isEqualTo(AttendanceStatus.EXCUSED);
        assertThat(absent.getNote()).isEqualTo("справка");
    }

    @Test
    void should_leaveSameState_when_sameRequestSentTwice() {
        List<AttendanceMarkCommand> marks = List.of(
                new AttendanceMarkCommand(BORISOV, AttendanceStatus.ABSENT, null),
                new AttendanceMarkCommand(ASANOVA, AttendanceStatus.PRESENT, null));

        LessonSheet first = service.mark(TEACHER, LESSON, marks);
        LessonSheet second = service.mark(TEACHER, LESSON, marks);

        assertThat(stored).hasSize(2);
        assertThat(second).isEqualTo(first);
    }

    @Test
    void should_keepOtherMarks_when_onlySomeStudentsSent() {
        stored.add(new AttendanceRecord(lesson, ASANOVA, AttendanceStatus.PRESENT, null, TEACHER, NOW));

        LessonSheet sheet = service.mark(
                TEACHER, LESSON, List.of(new AttendanceMarkCommand(BORISOV, AttendanceStatus.ABSENT, null)));

        assertThat(sheet.students())
                .extracting(m -> m.status())
                .containsExactly(AttendanceStatus.PRESENT, AttendanceStatus.ABSENT);
    }

    @Test
    void should_return403BeforeValidation_when_notTeacherOfCourse() {
        doThrow(new ForbiddenException("нет")).when(access).requireTeacher(4L, course);

        assertThatThrownBy(() -> service.mark(
                        4L, LESSON, List.of(new AttendanceMarkCommand(777L, AttendanceStatus.PRESENT, null))))
                .isInstanceOf(ForbiddenException.class);
        verify(attendance, never()).saveAllAndFlush(any());
    }

    @Test
    void should_reject_when_studentNotInLessonGroup() {
        assertThatThrownBy(() -> service.mark(
                        TEACHER, LESSON, List.of(new AttendanceMarkCommand(777L, AttendanceStatus.PRESENT, null))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("не учится в группе");
        verify(attendance, never()).saveAllAndFlush(any());
    }

    @Test
    void should_reject_when_studentListedTwice() {
        assertThatThrownBy(() -> service.mark(
                        TEACHER,
                        LESSON,
                        List.of(
                                new AttendanceMarkCommand(BORISOV, AttendanceStatus.PRESENT, null),
                                new AttendanceMarkCommand(BORISOV, AttendanceStatus.ABSENT, null))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("указан дважды");
    }

    @Test
    void should_reject_when_lessonNotStartedYet() {
        Lesson tomorrow = withId(lectureAt(NOW.plus(Duration.ofDays(1))), 56L);
        when(lessons.findById(56L)).thenReturn(Optional.of(tomorrow));

        assertThatThrownBy(() -> service.mark(
                        TEACHER, 56L, List.of(new AttendanceMarkCommand(BORISOV, AttendanceStatus.PRESENT, null))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("ещё не началось");
    }

    // --- course sheet -----------------------------------------------------------------------------------------------

    @Test
    void should_summariseEveryStudentAndCountMarksPerLesson_when_courseSheetRequested() {
        Lesson earlier = withId(lectureAt(NOW.minus(Duration.ofDays(1))), 54L);
        when(lessons.findStartedForCourse(COURSE, NOW)).thenReturn(List.of(lesson, earlier));
        when(attendance.findByCourseId(COURSE))
                .thenReturn(List.of(
                        new AttendanceRecord(earlier, BORISOV, AttendanceStatus.PRESENT, null, TEACHER, NOW),
                        new AttendanceRecord(lesson, BORISOV, AttendanceStatus.ABSENT, null, TEACHER, NOW),
                        new AttendanceRecord(earlier, ASANOVA, AttendanceStatus.LATE, null, TEACHER, NOW)));

        CourseSheet sheet = service.courseSheet(TEACHER, COURSE);

        verify(access).requireGroupRecordsReader(teacher, course);
        assertThat(sheet.lessons())
                .extracting(l -> l.lessonId(), l -> l.markedCount())
                .containsExactly(tuple(LESSON, 1), tuple(54L, 2));
        assertThat(sheet.students())
                .extracting(s -> s.fullName(), s -> s.summary().percent())
                .containsExactly(tuple("Асанова Айгерим", 100), tuple("Борисов Иван", 50));
    }

    @Test
    void should_return404_when_courseUnknown() {
        when(courses.findById(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.courseSheet(TEACHER, 1L)).isInstanceOf(NotFoundException.class);
        verifyNoInteractions(access);
    }

    // --- my attendance ----------------------------------------------------------------------------------------------

    @Test
    void should_returnCoursesAndHistory_when_student() {
        CourseOffering english = withId(new CourseOffering(group, new Subject("Английский", NOW), 5L, NOW), 11L);
        when(courses.findByGroupIds(Set.of(GROUP))).thenReturn(List.of(course, english));
        when(staff.namesOf(Set.of(TEACHER, 5L))).thenReturn(Map.of(TEACHER, "Шамилова Аяна", 5L, "Ким Мария"));
        Lesson earlier = withId(lectureAt(NOW.minus(Duration.ofDays(1))), 54L);
        when(attendance.findByStudentId(BORISOV))
                .thenReturn(List.of(
                        new AttendanceRecord(lesson, BORISOV, AttendanceStatus.ABSENT, null, TEACHER, NOW),
                        new AttendanceRecord(earlier, BORISOV, AttendanceStatus.LATE, "автобус", TEACHER, NOW)));

        MyAttendance my = service.my(BORISOV);

        assertThat(my.overall().percent()).isEqualTo(50);
        assertThat(my.courses())
                .extracting(
                        c -> c.subjectName(),
                        c -> c.teacherName(),
                        c -> c.summary().percent())
                .containsExactly(tuple("Английский", "Ким Мария", null), tuple("Базы данных", "Шамилова Аяна", 50));
        assertThat(my.history())
                .extracting(h -> h.lessonId(), h -> h.status(), h -> h.note())
                .containsExactly(
                        tuple(LESSON, AttendanceStatus.ABSENT, null), tuple(54L, AttendanceStatus.LATE, "автобус"));
    }

    @Test
    void should_return403_when_notStudent() {
        assertThatThrownBy(() -> service.my(TEACHER)).isInstanceOf(ForbiddenException.class);
        verify(attendance, never()).findByStudentId(any());
    }

    private Lesson lectureAt(Instant start) {
        return new Lecture(
                course, room, start, start.plus(Duration.ofMinutes(80)), null, NOW.minus(Duration.ofDays(30)));
    }

    @SuppressWarnings("unchecked")
    private static ArgumentCaptor<List<AttendanceRecord>> captor() {
        return ArgumentCaptor.forClass(List.class);
    }

    // Lesson subtypes declare no id of their own: walk up to the class that does.
    private static <T> T withId(T entity, long id) {
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("id");
                field.setAccessible(true);
                field.set(entity, id);
                return entity;
            } catch (NoSuchFieldException e) {
                // declared higher up
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("No id field in " + entity.getClass());
    }
}
