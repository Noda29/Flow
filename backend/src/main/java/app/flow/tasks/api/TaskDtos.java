package app.flow.tasks.api;

import app.flow.tasks.application.AssignmentView;
import app.flow.tasks.application.AuthoredTaskView;
import app.flow.tasks.application.CreateCourseTaskCommand;
import app.flow.tasks.application.CreatePersonalTaskCommand;
import app.flow.tasks.application.GradingPolicyView;
import app.flow.tasks.application.PersonView;
import app.flow.tasks.application.StudentGradeView;
import app.flow.tasks.application.StudentTaskView;
import app.flow.tasks.application.TaskDetailsView;
import app.flow.tasks.domain.Submission;
import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.grading.GradingMethod;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;

/**
 * Request and response records of the tasks API, kept together because each is a few lines. Deadlines are accepted
 * with an explicit offset ({@code 2026-05-20T18:00:00+06:00}) and returned in UTC.
 */
final class TaskDtos {

    private TaskDtos() {}

    // --- requests -------------------------------------------------------------------------------------------------

    record CreatePersonalTaskRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 4000) String description,
            Long courseId,
            OffsetDateTime deadline) {

        CreatePersonalTaskCommand toCommand() {
            return new CreatePersonalTaskCommand(title, description, courseId, instant(deadline));
        }
    }

    /** {@code studentIds} omitted = the whole group of the course. */
    record CreateCourseTaskRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 4000) String description,
            @NotNull Long courseId,
            Long lessonId,
            @NotNull OffsetDateTime deadline,
            List<@NotNull Long> studentIds,
            @Positive @Digits(integer = 4, fraction = 2) BigDecimal maxScore,
            @Positive @Digits(integer = 4, fraction = 2) BigDecimal weight) {

        CreateCourseTaskCommand toCommand() {
            return new CreateCourseTaskCommand(
                    title, description, courseId, lessonId, instant(deadline), studentIds, maxScore, weight);
        }
    }

    record ScoreRequest(
            @NotNull @PositiveOrZero @Digits(integer = 4, fraction = 2)
            BigDecimal score) {}

    /** {@code bestN} only with {@code BEST_N}. */
    record GradingPolicyRequest(
            @NotNull GradingMethod method, @Positive Integer bestN) {}

    // --- responses ------------------------------------------------------------------------------------------------

    record PersonResponse(Long id, String fullName) {
        static PersonResponse from(PersonView v) {
            return new PersonResponse(v.id(), v.fullName());
        }
    }

    record StudentTaskResponse(
            Long taskId,
            TaskKind kind,
            String title,
            Long courseId,
            String subjectName,
            Instant deadline,
            boolean overdue,
            TaskStatus status,
            BigDecimal score,
            BigDecimal maxScore,
            PersonResponse author,
            List<PersonResponse> assignees) {
        static StudentTaskResponse from(StudentTaskView v) {
            return new StudentTaskResponse(
                    v.taskId(),
                    v.kind(),
                    v.title(),
                    v.courseId(),
                    v.subjectName(),
                    v.deadline(),
                    v.overdue(),
                    v.status(),
                    v.score(),
                    v.maxScore(),
                    PersonResponse.from(v.author()),
                    v.assignees().stream().map(PersonResponse::from).toList());
        }
    }

    record AuthoredTaskResponse(
            Long taskId,
            TaskKind kind,
            String title,
            Long courseId,
            String subjectName,
            Instant deadline,
            int assigned,
            int submitted,
            int done) {
        static AuthoredTaskResponse from(AuthoredTaskView v) {
            return new AuthoredTaskResponse(
                    v.taskId(),
                    v.kind(),
                    v.title(),
                    v.courseId(),
                    v.subjectName(),
                    v.deadline(),
                    v.assigned(),
                    v.submitted(),
                    v.done());
        }
    }

    record AssignmentResponse(
            PersonResponse student,
            TaskStatus status,
            BigDecimal score,

            @Schema(description = "Ссылка на работу при сдаче; видят только автор задачи и сам студент")
            String submissionLink,

            @Schema(description = "Комментарий студента при сдаче; видят только автор задачи и сам студент")
            String submissionComment) {
        static AssignmentResponse from(AssignmentView v) {
            return new AssignmentResponse(
                    PersonResponse.from(v.student()), v.status(), v.score(), v.submissionLink(), v.submissionComment());
        }
    }

    /** Optional body of «Сдать на проверку». */
    record AdvanceRequest(
            @Schema(description = "Ссылка на работу (http или https), только при сдаче на проверку")
            @Size(max = Submission.MAX_LINK_LENGTH)
            String submissionLink,

            @Schema(description = "Комментарий для преподавателя, только при сдаче на проверку")
            @Size(max = Submission.MAX_COMMENT_LENGTH)
            String submissionComment) {
        Submission toSubmission() {
            return new Submission(submissionLink, submissionComment);
        }
    }

    record TaskDetailsResponse(
            Long taskId,
            TaskKind kind,
            String title,
            String description,
            Long courseId,
            String subjectName,
            Long lessonId,
            Instant deadline,
            boolean requiresReview,
            BigDecimal maxScore,
            PersonResponse author,
            List<AssignmentResponse> assignments) {
        static TaskDetailsResponse from(TaskDetailsView v) {
            return new TaskDetailsResponse(
                    v.taskId(),
                    v.kind(),
                    v.title(),
                    v.description(),
                    v.courseId(),
                    v.subjectName(),
                    v.lessonId(),
                    v.deadline(),
                    v.requiresReview(),
                    v.maxScore(),
                    PersonResponse.from(v.author()),
                    v.assignments().stream().map(AssignmentResponse::from).toList());
        }
    }

    record GradingPolicyResponse(Long courseId, GradingMethod method, Integer bestN) {
        static GradingPolicyResponse from(GradingPolicyView v) {
            return new GradingPolicyResponse(v.courseId(), v.method(), v.bestN());
        }
    }

    record StudentGradeResponse(PersonResponse student, int gradedWorks, BigDecimal finalPercent) {
        static StudentGradeResponse from(StudentGradeView v) {
            return new StudentGradeResponse(PersonResponse.from(v.student()), v.gradedWorks(), v.finalPercent());
        }
    }

    private static Instant instant(OffsetDateTime value) {
        return value == null ? null : value.toInstant();
    }
}
