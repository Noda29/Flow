package app.flow.tasks.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.CourseView;
import app.flow.shared.domain.DomainEvent;
import app.flow.shared.domain.DomainEventPublisher;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import app.flow.tasks.domain.GroupTask;
import app.flow.tasks.domain.PersonalTask;
import app.flow.tasks.domain.Task;
import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskRepository;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.TeacherTask;
import app.flow.tasks.domain.event.AssignmentGraded;
import app.flow.tasks.domain.event.AssignmentStatusChanged;
import app.flow.tasks.domain.event.TaskCreated;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class TaskServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant DEADLINE = NOW.plusSeconds(86_400);
    private static final long TEACHER = 3L;
    private static final long ANNA = 7L;
    private static final long BORIS = 8L;
    private static final long COURSE = 44L;
    private static final long GROUP = 11L;
    private static final CourseView COURSE_VIEW =
            new CourseView(COURSE, GROUP, "D-23-2", 22L, "UX-UI", TEACHER, "Преподаватель");

    private static final UserView ANNA_VIEW = new UserView(ANNA, "a@flow.kg", "Анна", Role.STUDENT, GROUP);

    private final TaskRepository tasks = mock(TaskRepository.class);
    private final PeopleGateway people = mock(PeopleGateway.class);
    private final LearningGateway learning = mock(LearningGateway.class);
    private final DomainEventPublisher events = mock(DomainEventPublisher.class);
    private final TaskService service =
            new TaskService(tasks, people, learning, events, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(tasks.save(any(Task.class))).thenAnswer(inv -> inv.getArgument(0));
        when(people.requireStudent(ANNA)).thenReturn(ANNA_VIEW);
        when(learning.requireTaughtBy(COURSE, TEACHER)).thenReturn(COURSE_VIEW);
        when(people.studentIdsOfGroup(GROUP)).thenReturn(List.of(ANNA, BORIS));
    }

    // --- creation -------------------------------------------------------------------------------------------------

    @Test
    void should_createPersonalTaskForStudent_when_courseIsOfTheirGroup() {
        service.createPersonal(ANNA, new CreatePersonalTaskCommand("Своё", null, COURSE, null));

        Task saved = savedTask();
        assertThat(saved).isInstanceOf(PersonalTask.class);
        assertThat(saved.getCreatedAt()).isEqualTo(NOW);
        verify(learning).requireStudiedBy(COURSE, ANNA_VIEW);
    }

    @Test
    void should_refusePersonalTask_when_userIsNotStudent() {
        when(people.requireStudent(TEACHER)).thenThrow(new ForbiddenException("только студенту"));

        assertThatThrownBy(() -> service.createPersonal(TEACHER, new CreatePersonalTaskCommand("x", null, null, null)))
                .isInstanceOf(ForbiddenException.class);
        verify(tasks, never()).save(any());
    }

    @Test
    void should_assignWholeGroup_when_teacherGivesNoStudents() {
        service.createCourseTask(TEACHER, TaskKind.TEACHER, courseTask(null, null));

        assertThat(savedTask()).isInstanceOf(TeacherTask.class);
        assertThat(savedTask().getAssignments())
                .extracting(a -> a.getStudentId())
                .containsExactly(ANNA, BORIS);
    }

    @Test
    void should_createTeamTask_when_kindIsGroup() {
        service.createCourseTask(TEACHER, TaskKind.GROUP, courseTask(List.of(ANNA, BORIS), null));

        assertThat(savedTask()).isInstanceOf(GroupTask.class);
    }

    @Test
    void should_rejectStudentsOutsideGroup_when_creatingCourseTask() {
        assertThatThrownBy(
                        () -> service.createCourseTask(TEACHER, TaskKind.TEACHER, courseTask(List.of(ANNA, 99L), null)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("99");
        verify(tasks, never()).save(any());
    }

    @Test
    void should_rejectLesson_when_notGradedLessonOfCourse() {
        when(learning.isGradedLessonOf(55L, COURSE)).thenReturn(false);

        assertThatThrownBy(() -> service.createCourseTask(TEACHER, TaskKind.TEACHER, courseTask(null, 55L)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_keepLesson_when_gradedLessonOfCourse() {
        when(learning.isGradedLessonOf(55L, COURSE)).thenReturn(true);

        service.createCourseTask(TEACHER, TaskKind.TEACHER, courseTask(null, 55L));

        assertThat(savedTask().getLessonId()).isEqualTo(55L);
    }

    @Test
    void should_refuseCourseTask_when_teacherDoesNotTeachCourse() {
        when(learning.requireTaughtBy(COURSE, 4L)).thenThrow(new ForbiddenException("другой преподаватель"));

        assertThatThrownBy(() -> service.createCourseTask(4L, TaskKind.TEACHER, courseTask(null, null)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void should_refusePersonalKind_when_createdAsCourseTask() {
        assertThatThrownBy(() -> service.createCourseTask(TEACHER, TaskKind.PERSONAL, courseTask(null, null)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // --- status changes -------------------------------------------------------------------------------------------

    @Test
    void should_advanceOwnAssignmentAndFlush_when_studentAssigned() {
        TeacherTask task = teacherTask();
        when(tasks.findById(1L)).thenReturn(Optional.of(task));

        service.advance(ANNA, 1L);

        assertThat(task.findAssignment(ANNA).orElseThrow().getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        verify(tasks).saveAndFlush(task);
    }

    @Test
    void should_return404_when_studentNotAssigned() {
        when(tasks.findById(1L)).thenReturn(Optional.of(teacherTask()));

        assertThatThrownBy(() -> service.advance(99L, 1L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void should_turnWrongStatusIntoConflict_when_acceptingUnsubmittedWork() {
        TeacherTask task = teacherTask();
        when(tasks.findById(1L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> service.accept(TEACHER, 1L, ANNA)).isInstanceOf(ConflictException.class);
        verify(tasks, never()).saveAndFlush(any());
    }

    @Test
    void should_refuseReview_when_callerIsNotAuthor() {
        when(tasks.findById(1L)).thenReturn(Optional.of(teacherTask()));

        assertThatThrownBy(() -> service.sendBack(ANNA, 1L, ANNA)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void should_acceptAndGrade_when_authorReviewsSubmittedWork() {
        TeacherTask task = teacherTask();
        when(tasks.findById(1L)).thenReturn(Optional.of(task));
        service.advance(ANNA, 1L);
        service.advance(ANNA, 1L);

        service.accept(TEACHER, 1L, ANNA);
        service.grade(TEACHER, 1L, ANNA, new BigDecimal("8"));

        assertThat(task.findAssignment(ANNA).orElseThrow().getScore()).isEqualByComparingTo("8");
    }

    @Test
    void should_keep400_when_scoreInvalid() {
        TeacherTask task = teacherTask();
        when(tasks.findById(1L)).thenReturn(Optional.of(task));
        service.advance(ANNA, 1L);
        service.advance(ANNA, 1L);
        service.accept(TEACHER, 1L, ANNA);

        assertThatThrownBy(() -> service.grade(TEACHER, 1L, ANNA, new BigDecimal("11")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    // --- events ---------------------------------------------------------------------------------------------------

    @Test
    void should_publishTaskCreatedWithAssignees_when_courseTaskCreated() {
        service.createCourseTask(TEACHER, TaskKind.TEACHER, courseTask(null, null));

        assertThat(publishedEvents()).singleElement().isInstanceOfSatisfying(TaskCreated.class, e -> {
            assertThat(e.studentIds()).containsExactly(ANNA, BORIS);
            assertThat(e.authorId()).isEqualTo(TEACHER);
            assertThat(e.occurredAt()).isEqualTo(NOW);
        });
    }

    @Test
    void should_publishStatusChange_when_studentAdvances() {
        when(tasks.findById(1L)).thenReturn(Optional.of(teacherTask()));

        service.advance(ANNA, 1L);

        assertThat(publishedEvents()).singleElement().isInstanceOfSatisfying(AssignmentStatusChanged.class, e -> {
            assertThat(e.studentId()).isEqualTo(ANNA);
            assertThat(e.from()).isEqualTo(TaskStatus.TODO);
            assertThat(e.to()).isEqualTo(TaskStatus.IN_PROGRESS);
        });
    }

    @Test
    void should_publishNothing_when_transitionRefused() {
        TeacherTask task = teacherTask();
        when(tasks.findById(1L)).thenReturn(Optional.of(task));

        assertThatThrownBy(() -> service.accept(TEACHER, 1L, ANNA)).isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> service.grade(TEACHER, 1L, ANNA, BigDecimal.ONE))
                .isInstanceOf(ConflictException.class);

        verify(events, never()).publish(any());
    }

    @Test
    void should_publishGradeOnlyWhenScoreChanges_when_authorGradesTwice() {
        TeacherTask task = teacherTask();
        when(tasks.findById(1L)).thenReturn(Optional.of(task));
        service.advance(ANNA, 1L);
        service.advance(ANNA, 1L);
        service.accept(TEACHER, 1L, ANNA);

        service.grade(TEACHER, 1L, ANNA, new BigDecimal("8"));
        service.grade(TEACHER, 1L, ANNA, new BigDecimal("8.00")); // same score: nothing new to tell
        service.grade(TEACHER, 1L, ANNA, new BigDecimal("9"));

        List<AssignmentGraded> graded = publishedEvents().stream()
                .filter(AssignmentGraded.class::isInstance)
                .map(AssignmentGraded.class::cast)
                .toList();
        assertThat(graded)
                .extracting(AssignmentGraded::score)
                .usingElementComparator(BigDecimal::compareTo)
                .containsExactly(new BigDecimal("8"), new BigDecimal("9"));
        assertThat(graded).allSatisfy(e -> {
            assertThat(e.studentId()).isEqualTo(ANNA);
            assertThat(e.graderId()).isEqualTo(TEACHER);
            assertThat(e.maxScore()).isEqualByComparingTo(BigDecimal.TEN);
            assertThat(e.occurredAt()).isEqualTo(NOW);
        });
    }

    private List<DomainEvent> publishedEvents() {
        ArgumentCaptor<DomainEvent> captor = ArgumentCaptor.forClass(DomainEvent.class);
        verify(events, atLeast(0)).publish(captor.capture());
        return captor.getAllValues();
    }

    private Task savedTask() {
        ArgumentCaptor<Task> captor = ArgumentCaptor.forClass(Task.class);
        verify(tasks).save(captor.capture());
        return captor.getValue();
    }

    private static CreateCourseTaskCommand courseTask(List<Long> students, Long lessonId) {
        return new CreateCourseTaskCommand("Эссе", null, COURSE, lessonId, DEADLINE, students, BigDecimal.TEN, null);
    }

    private static TeacherTask teacherTask() {
        return new TeacherTask(
                "Эссе", null, TEACHER, COURSE, null, DEADLINE, List.of(ANNA, BORIS), BigDecimal.TEN, null, NOW);
    }
}
