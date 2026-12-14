package app.flow.tasks.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.CourseView;
import app.flow.shared.error.ForbiddenException;
import app.flow.tasks.domain.TaskAssignment;
import app.flow.tasks.domain.TaskRepository;
import app.flow.tasks.domain.TeacherTask;
import app.flow.tasks.domain.grading.CourseGradingPolicy;
import app.flow.tasks.domain.grading.CourseGradingPolicyRepository;
import app.flow.tasks.domain.grading.GradingMethod;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class GradingServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long TEACHER = 3L;
    private static final long ANNA = 7L;
    private static final long BORIS = 8L;
    private static final long COURSE = 44L;
    private static final long GROUP = 11L;
    private static final CourseView COURSE_VIEW =
            new CourseView(COURSE, GROUP, "D-23-2", 22L, "UX-UI", TEACHER, "Преподаватель");

    private final CourseGradingPolicyRepository policies = mock(CourseGradingPolicyRepository.class);
    private final TaskRepository tasks = mock(TaskRepository.class);
    private final PeopleGateway people = mock(PeopleGateway.class);
    private final LearningGateway learning = mock(LearningGateway.class);
    private final GradingService service = new GradingService(policies, tasks, people, learning);

    @BeforeEach
    void setUp() {
        when(learning.course(COURSE)).thenReturn(COURSE_VIEW);
        when(learning.requireTaughtOrCuratedBy(COURSE, TEACHER)).thenReturn(COURSE_VIEW);
        when(learning.requireTaughtBy(COURSE, TEACHER)).thenReturn(COURSE_VIEW);
        when(people.studentIdsOfGroup(GROUP)).thenReturn(List.of(ANNA, BORIS));
        when(people.namesOf(any())).thenReturn(Map.of(ANNA, "Анна", BORIS, "Борис"));
        when(policies.save(any(CourseGradingPolicy.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void should_reportWeightedDefault_when_courseHasNoPolicy() {
        when(policies.findById(COURSE)).thenReturn(Optional.empty());

        assertThat(service.policy(TEACHER, COURSE).method()).isEqualTo(GradingMethod.WEIGHTED);
    }

    @Test
    void should_storeNewPolicy_when_teacherChangesIt() {
        when(policies.findById(COURSE)).thenReturn(Optional.empty());

        GradingPolicyView view = service.changePolicy(TEACHER, COURSE, GradingMethod.BEST_N, 3);

        assertThat(view.method()).isEqualTo(GradingMethod.BEST_N);
        assertThat(view.bestN()).isEqualTo(3);
        verify(policies).save(any(CourseGradingPolicy.class));
    }

    @Test
    void should_refusePolicyChange_when_notTeacherOfCourse() {
        when(learning.requireTaughtBy(COURSE, 4L)).thenThrow(new ForbiddenException("другой преподаватель"));

        assertThatThrownBy(() -> service.changePolicy(4L, COURSE, GradingMethod.SIMPLE, null))
                .isInstanceOf(ForbiddenException.class);
        verify(policies, never()).save(any());
    }

    @Test
    void should_gradeWholeGroupWithCoursePolicy_when_teacherAsks() {
        when(policies.findById(COURSE))
                .thenReturn(Optional.of(new CourseGradingPolicy(COURSE, GradingMethod.SIMPLE, null)));
        TeacherTask lab = new TeacherTask(
                "Лаба",
                null,
                TEACHER,
                COURSE,
                null,
                NOW.plusSeconds(60),
                List.of(ANNA, BORIS),
                BigDecimal.TEN,
                null,
                NOW);
        TaskAssignment anna = lab.findAssignment(ANNA).orElseThrow();
        anna.advanceByStudent();
        anna.advanceByStudent();
        anna.accept();
        anna.grade(new BigDecimal("7"));
        when(tasks.findByCourseWithAssignments(COURSE)).thenReturn(List.of(lab));

        List<StudentGradeView> grades = service.courseGrades(TEACHER, COURSE);

        assertThat(grades).hasSize(2);
        assertThat(grades.get(0).student()).isEqualTo(new PersonView(ANNA, "Анна"));
        assertThat(grades.get(0).finalPercent()).isEqualByComparingTo("70");
        assertThat(grades.get(1).finalPercent()).isNull();
    }

    @Test
    void should_returnOwnGrade_when_studentOfCourseGroupAsks() {
        UserView anna = new UserView(ANNA, "a@flow.kg", "Анна", Role.STUDENT, GROUP);
        when(people.requireStudent(ANNA)).thenReturn(anna);
        when(policies.findById(COURSE)).thenReturn(Optional.empty());
        when(tasks.findByCourseWithAssignments(COURSE)).thenReturn(List.of());

        StudentGradeView grade = service.myGrade(ANNA, COURSE);

        verify(learning).requireStudiedBy(COURSE, anna);
        assertThat(grade.gradedWorks()).isZero();
        assertThat(grade.finalPercent()).isNull();
    }

    @Test
    void should_gradeWholeGroup_when_curatorAsks() {
        long curator = 5L;
        when(learning.requireTaughtOrCuratedBy(COURSE, curator)).thenReturn(COURSE_VIEW);
        when(policies.findById(COURSE)).thenReturn(Optional.empty());
        when(tasks.findByCourseWithAssignments(COURSE)).thenReturn(List.of());

        assertThat(service.courseGrades(curator, COURSE)).hasSize(2);
    }

    @Test
    void should_refuseGrades_when_notTeacherNorCurator() {
        when(learning.requireTaughtOrCuratedBy(COURSE, 9L)).thenThrow(new ForbiddenException("нет доступа"));

        assertThatThrownBy(() -> service.courseGrades(9L, COURSE)).isInstanceOf(ForbiddenException.class);
    }
}
