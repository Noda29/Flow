package app.flow.tasks.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.learning.application.CourseView;
import app.flow.shared.error.NotFoundException;
import app.flow.tasks.domain.TaskAssignment;
import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskRepository;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.TeacherTask;
import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TaskQueryServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long TEACHER = 3L;
    private static final long ANNA = 7L;
    private static final long BORIS = 8L;
    private static final long COURSE = 44L;

    private final TaskRepository tasks = mock(TaskRepository.class);
    private final PeopleGateway people = mock(PeopleGateway.class);
    private final LearningGateway learning = mock(LearningGateway.class);
    // The clock stands after the deadline, so open work is overdue.
    private final TaskQueryService service =
            new TaskQueryService(tasks, people, learning, Clock.fixed(NOW.plusSeconds(7_200), ZoneOffset.UTC));

    private TeacherTask task;

    @BeforeEach
    void setUp() {
        task = new TeacherTask(
                "Эссе",
                null,
                TEACHER,
                COURSE,
                null,
                NOW.plusSeconds(3_600),
                List.of(ANNA, BORIS),
                BigDecimal.TEN,
                null,
                NOW);
        withId(task, 1L); // as if loaded from the database
        when(people.namesOf(any())).thenReturn(Map.of(TEACHER, "Преподаватель", ANNA, "Анна", BORIS, "Борис"));
        when(learning.coursesByIds(any()))
                .thenReturn(
                        Map.of(COURSE, new CourseView(COURSE, 11L, "D-23-2", 22L, "UX-UI", TEACHER, "Преподаватель")));
        when(learning.course(COURSE)).thenReturn(new CourseView(COURSE, 11L, "D-23-2", 22L, "UX-UI", TEACHER, "П"));
    }

    @Test
    void should_askForOpenStatusesAndAllKinds_when_doneFalseAndNoKinds() {
        when(tasks.findAssignmentsOfStudent(eq(ANNA), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of());

        service.myTasks(ANNA, null, false, 0, 20);

        verify(tasks)
                .findAssignmentsOfStudent(
                        ANNA,
                        EnumSet.allOf(TaskKind.class),
                        EnumSet.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS, TaskStatus.SUBMITTED),
                        0,
                        20);
    }

    @Test
    void should_buildCardWithSubjectAuthorTeamAndOverdue_when_listingMyTasks() {
        TaskAssignment own = task.findAssignment(ANNA).orElseThrow();
        when(tasks.findAssignmentsOfStudent(eq(ANNA), any(), any(), anyInt(), anyInt()))
                .thenReturn(List.of(own));
        when(tasks.findAssignmentsOfTasks(any())).thenReturn(task.getAssignments());
        when(tasks.countAssignmentsOfStudent(eq(ANNA), any(), any())).thenReturn(1L);

        StudentTaskView card = service.myTasks(ANNA, List.of(TaskKind.TEACHER), null, 0, 20)
                .items()
                .getFirst();

        assertThat(card.subjectName()).isEqualTo("UX-UI");
        assertThat(card.author()).isEqualTo(new PersonView(TEACHER, "Преподаватель"));
        assertThat(card.assignees()).extracting(PersonView::fullName).containsExactly("Анна", "Борис");
        assertThat(card.overdue()).isTrue();
        assertThat(card.status()).isEqualTo(TaskStatus.TODO);
        assertThat(card.maxScore()).isEqualByComparingTo("10");
    }

    @Test
    void should_showOnlyOwnScoreToStudent_when_viewingDetails() {
        scoreAll();
        when(tasks.findById(1L)).thenReturn(Optional.of(task));

        TaskDetailsView asAnna = service.details(ANNA, 1L);
        TaskDetailsView asTeacher = service.details(TEACHER, 1L);

        assertThat(asAnna.assignments()).extracting(AssignmentView::score).containsExactly(new BigDecimal("6"), null);
        assertThat(asTeacher.assignments())
                .extracting(AssignmentView::score)
                .containsExactly(new BigDecimal("6"), new BigDecimal("9"));
    }

    @Test
    void should_hideTask_when_viewerNeitherAuthorNorAssignee() {
        when(tasks.findById(1L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> service.details(99L, 1L)).isInstanceOf(NotFoundException.class);
    }

    /** Sets the id the database would assign; the field is declared in a superclass. */
    @Test
    void should_askForWorkOnStudentsSideWithinWindow_when_lookingForDueWork() {
        Instant now = NOW.plusSeconds(7_200);
        when(tasks.findAssignmentsDueBetween(any(), any(), any())).thenReturn(task.getAssignments());

        List<DueAssignmentView> due = service.dueWithin(Duration.ofHours(24));

        verify(tasks)
                .findAssignmentsDueBetween(
                        EnumSet.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS), now, now.plus(Duration.ofHours(24)));
        assertThat(due).extracting(DueAssignmentView::studentId).containsExactly(ANNA, BORIS);
        assertThat(due).allSatisfy(d -> {
            assertThat(d.taskId()).isEqualTo(1L);
            assertThat(d.title()).isEqualTo("Эссе");
            assertThat(d.deadline()).isEqualTo(NOW.plusSeconds(3_600));
        });
    }

    private static void withId(Object entity, long id) {
        for (Class<?> type = entity.getClass(); type != null; type = type.getSuperclass()) {
            try {
                Field field = type.getDeclaredField("id");
                field.setAccessible(true);
                field.set(entity, id);
                return;
            } catch (NoSuchFieldException e) {
                // keep looking in the superclass
            } catch (IllegalAccessException e) {
                throw new IllegalStateException(e);
            }
        }
        throw new IllegalStateException("No id field on " + entity.getClass());
    }

    private void scoreAll() {
        score(ANNA, "6");
        score(BORIS, "9");
    }

    private void score(long student, String value) {
        TaskAssignment a = task.findAssignment(student).orElseThrow();
        a.advanceByStudent();
        a.advanceByStudent();
        a.accept();
        a.grade(new BigDecimal(value));
    }
}
