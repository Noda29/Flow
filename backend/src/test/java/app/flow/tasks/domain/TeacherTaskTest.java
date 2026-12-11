package app.flow.tasks.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class TeacherTaskTest extends TaskContractTest<TeacherTask> {

    private static final long TEACHER = 3L;
    private static final List<Long> STUDENTS = List.of(7L, 8L, 9L);

    @Override
    protected TeacherTask create(String title, Long courseOfferingId, Instant deadline) {
        return new TeacherTask(title, null, TEACHER, courseOfferingId, null, deadline, STUDENTS, null, null, NOW);
    }

    @Override
    protected TaskKind expectedKind() {
        return TaskKind.TEACHER;
    }

    @Override
    protected boolean expectedReview() {
        return true;
    }

    @Override
    protected boolean expectedBelongsToCourse() {
        return true;
    }

    @Override
    protected long expectedAuthor() {
        return TEACHER;
    }

    @Override
    protected List<Long> expectedAssignees() {
        return STUDENTS;
    }

    @Test
    void should_gradeLesson_when_linkedToOne() {
        TeacherTask lab =
                new TeacherTask("Лабораторная №3", null, TEACHER, COURSE, 55L, DEADLINE, STUDENTS, null, null, NOW);

        assertThat(lab.gradesLesson()).isTrue();
        assertThat(lab.getLessonId()).isEqualTo(55L);
        assertThat(valid().gradesLesson()).isFalse();
    }

    @Test
    void should_reject_when_noStudents() {
        assertThatThrownBy(() ->
                        new TeacherTask("Эссе", null, TEACHER, COURSE, null, DEADLINE, List.of(), null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("at least 1");
    }

    @Test
    void should_reject_when_studentListedTwice() {
        assertThatThrownBy(() -> new TeacherTask(
                        "Эссе", null, TEACHER, COURSE, null, DEADLINE, List.of(7L, 7L), null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("duplicates");
    }

    @Test
    void should_reject_when_studentIdNull() {
        List<Long> withNull = Arrays.asList(7L, null);

        assertThatThrownBy(
                        () -> new TeacherTask("Эссе", null, TEACHER, COURSE, null, DEADLINE, withNull, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_returnToWork_when_teacherSendsSubmissionBack() {
        TaskAssignment assignment = valid().getAssignments().getFirst();
        assignment.advance();
        assignment.advance();

        assertThat(assignment.moveTo(TaskStatus.IN_PROGRESS)).isEqualTo(TaskStatus.IN_PROGRESS);
    }
}
