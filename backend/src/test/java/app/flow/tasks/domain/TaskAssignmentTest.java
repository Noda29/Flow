package app.flow.tasks.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Who may move an assignment where, and how accepted work is scored. */
class TaskAssignmentTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant DEADLINE = NOW.plusSeconds(86_400);

    @Test
    void should_letStudentTakeAndSubmit_when_reviewedTask() {
        TaskAssignment a = graded("10", "2");

        assertThat(a.advanceByStudent()).isEqualTo(TaskStatus.IN_PROGRESS);
        assertThat(a.advanceByStudent()).isEqualTo(TaskStatus.SUBMITTED);
    }

    @Test
    void should_notLetStudentMoveWork_when_waitingForReview() {
        TaskAssignment a = submitted();

        assertThatThrownBy(a::advanceByStudent).isInstanceOf(IllegalStatusTransitionException.class);
        assertThat(a.getStatus()).isEqualTo(TaskStatus.SUBMITTED);
    }

    @Test
    void should_letStudentFinishDirectly_when_personalTask() {
        TaskAssignment a = new PersonalTask("Своё", null, 7L, null, null, NOW)
                .getAssignments()
                .getFirst();
        a.advanceByStudent();

        assertThat(a.advanceByStudent()).isEqualTo(TaskStatus.DONE);
    }

    @Test
    void should_keepSubmission_when_studentHandsInWithLink() {
        TaskAssignment a = graded("10", "1");
        a.advanceByStudent();

        a.advanceByStudent(new Submission("https://github.com/anna/lab", "Готово"));

        assertThat(a.getStatus()).isEqualTo(TaskStatus.SUBMITTED);
        assertThat(a.getSubmission()).isEqualTo(new Submission("https://github.com/anna/lab", "Готово"));
    }

    @Test
    void should_refuseSubmission_when_stepIsNotHandingIn() {
        TaskAssignment fresh = graded("10", "1");
        TaskAssignment personal = new PersonalTask("Своё", null, 7L, null, null, NOW)
                .getAssignments()
                .getFirst();
        personal.advanceByStudent();
        Submission link = new Submission("https://example.com", null);

        assertThatThrownBy(() -> fresh.advanceByStudent(link)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> personal.advanceByStudent(link)).isInstanceOf(IllegalArgumentException.class);
        assertThat(fresh.getStatus()).isEqualTo(TaskStatus.TODO);
        assertThat(personal.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    void should_keepLastSubmissionUntilResubmitted_when_workSentBack() {
        TaskAssignment a = graded("10", "1");
        a.advanceByStudent();
        a.advanceByStudent(new Submission("https://example.com/v1", null));

        a.sendBack();
        assertThat(a.getSubmission().link()).isEqualTo("https://example.com/v1");

        a.advanceByStudent(new Submission("https://example.com/v2", "Исправил"));
        assertThat(a.getSubmission()).isEqualTo(new Submission("https://example.com/v2", "Исправил"));
    }

    @Test
    void should_acceptOrSendBack_when_submitted() {
        TaskAssignment accepted = submitted();
        TaskAssignment returned = submitted();

        assertThat(accepted.accept()).isEqualTo(TaskStatus.DONE);
        assertThat(returned.sendBack()).isEqualTo(TaskStatus.IN_PROGRESS);
    }

    @Test
    void should_refuseReviewerActions_when_notSubmitted() {
        TaskAssignment fresh = graded("10", null);

        assertThatThrownBy(fresh::accept).isInstanceOf(IllegalStatusTransitionException.class);
        // The matrix allows TODO -> IN_PROGRESS, but that is "taking" work, not "sending it back".
        assertThatThrownBy(fresh::sendBack).isInstanceOf(IllegalStatusTransitionException.class);
        assertThat(fresh.getStatus()).isEqualTo(TaskStatus.TODO);
    }

    @Test
    void should_scoreAcceptedWork_when_withinMaximum() {
        TaskAssignment a = accepted("10", "2");

        a.grade(new BigDecimal("7.5"));

        assertThat(a.getScore()).isEqualByComparingTo("7.5");
        assertThat(a.gradedWork()).hasValueSatisfying(work -> {
            assertThat(work.points()).isEqualByComparingTo("7.5");
            assertThat(work.maxPoints()).isEqualByComparingTo("10");
            assertThat(work.weight()).isEqualByComparingTo("2");
        });
    }

    @Test
    void should_allowCorrectingScore_when_gradedAgain() {
        TaskAssignment a = accepted("10", null);
        a.grade(new BigDecimal("5"));

        a.grade(new BigDecimal("6"));

        assertThat(a.getScore()).isEqualByComparingTo("6");
    }

    @Test
    void should_refuseScore_when_workNotAccepted() {
        TaskAssignment a = submitted();

        assertThatThrownBy(() -> a.grade(BigDecimal.ONE)).isInstanceOf(IllegalStateException.class);
        assertThat(a.gradedWork()).isEmpty();
    }

    @Test
    void should_refuseScore_when_outOfRangeOrTooPrecise() {
        TaskAssignment a = accepted("10", null);

        assertThatThrownBy(() -> a.grade(new BigDecimal("10.01"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> a.grade(new BigDecimal("-1"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> a.grade(new BigDecimal("1.005"))).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> a.grade(null)).isInstanceOf(IllegalArgumentException.class);
        assertThat(a.getScore()).isNull();
    }

    @Test
    void should_refuseScore_when_taskNotGraded() {
        TaskAssignment a = accepted(null, null);

        assertThatThrownBy(() -> a.grade(BigDecimal.ONE))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not graded");
    }

    @Test
    void should_refuseScore_when_personalTask() {
        TaskAssignment a = new PersonalTask("Своё", null, 7L, null, null, NOW)
                .getAssignments()
                .getFirst();
        a.advanceByStudent();
        a.advanceByStudent();

        assertThatThrownBy(() -> a.grade(BigDecimal.ONE)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_validateMaxScoreAndDefaultWeight_when_taskCreated() {
        assertThatThrownBy(() -> teacherTask("0", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> teacherTask("10.555", null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> teacherTask("10", "-1")).isInstanceOf(IllegalArgumentException.class);
        assertThat(teacherTask("10", null).getWeight()).isEqualByComparingTo("1");
        assertThat(teacherTask(null, null).isGraded()).isFalse();
    }

    private TaskAssignment accepted(String maxScore, String weight) {
        TaskAssignment a = graded(maxScore, weight);
        a.advanceByStudent();
        a.advanceByStudent();
        a.accept();
        return a;
    }

    private TaskAssignment submitted() {
        TaskAssignment a = graded("10", null);
        a.advanceByStudent();
        a.advanceByStudent();
        return a;
    }

    private TaskAssignment graded(String maxScore, String weight) {
        return teacherTask(maxScore, weight).getAssignments().getFirst();
    }

    private static TeacherTask teacherTask(String maxScore, String weight) {
        return new TeacherTask(
                "Эссе",
                null,
                3L,
                44L,
                null,
                DEADLINE,
                List.of(7L),
                maxScore == null ? null : new BigDecimal(maxScore),
                weight == null ? null : new BigDecimal(weight),
                NOW);
    }
}
