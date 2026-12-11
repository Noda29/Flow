package app.flow.tasks.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import jakarta.persistence.DiscriminatorValue;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

/**
 * Contract every {@link Task} subtype must honour (Liskov substitution). Subtype tests only state what differs; all
 * behaviour checks below run for each subtype, so code working with {@code Task} can rely on them for any kind.
 */
abstract class TaskContractTest<T extends Task> {

    static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    static final Instant DEADLINE = NOW.plus(Duration.ofDays(7));
    static final long COURSE = 44L;

    /** A task of this kind with the given title, course and deadline; everything else valid. */
    protected abstract T create(String title, Long courseOfferingId, Instant deadline);

    protected abstract TaskKind expectedKind();

    protected abstract boolean expectedReview();

    /** Whether course and deadline are mandatory for this kind. */
    protected abstract boolean expectedBelongsToCourse();

    protected abstract long expectedAuthor();

    /** Students that {@link #valid()} is assigned to, in order. */
    protected abstract List<Long> expectedAssignees();

    T valid() {
        return create("Сделать адаптивную вёрстку", COURSE, DEADLINE);
    }

    // --- what each subtype answers for itself ------------------------------------------------------------------------

    @Test
    void should_returnOwnKind_when_asked() {
        assertThat(valid().kind()).isEqualTo(expectedKind());
    }

    @Test
    void should_haveDiscriminatorEqualToKindName_when_mapped() {
        DiscriminatorValue discriminator = valid().getClass().getAnnotation(DiscriminatorValue.class);

        assertThat(discriminator).isNotNull();
        assertThat(discriminator.value()).isEqualTo(expectedKind().name());
    }

    @Test
    void should_reportReviewAsExpected_when_asked() {
        assertThat(valid().requiresReview()).isEqualTo(expectedReview());
    }

    @Test
    void should_requireCourseOnlyWhereKindNeedsIt_when_courseMissing() {
        if (expectedBelongsToCourse()) {
            assertThatThrownBy(() -> create("Задача", null, DEADLINE))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("courseOfferingId");
        } else {
            assertThat(create("Задача", null, DEADLINE).getCourseOfferingId()).isNull();
        }
    }

    @Test
    void should_requireDeadlineOnlyWhereKindNeedsIt_when_deadlineMissing() {
        if (expectedBelongsToCourse()) {
            assertThatThrownBy(() -> create("Задача", COURSE, null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("deadline");
        } else {
            assertThat(create("Задача", COURSE, null).getDeadline()).isNull();
        }
    }

    @Test
    void should_requireDeadlineOnlyWhereKindNeedsIt_when_deadlineCleared() {
        T task = valid();

        if (expectedBelongsToCourse()) {
            assertThatThrownBy(() -> task.changeDeadline(null)).isInstanceOf(IllegalArgumentException.class);
            assertThat(task.getDeadline()).isEqualTo(DEADLINE);
        } else {
            task.changeDeadline(null);
            assertThat(task.getDeadline()).isNull();
        }
    }

    // --- common behaviour -------------------------------------------------------------------------------------------

    @Test
    void should_keepAuthorCourseAndTrimmedTitle_when_created() {
        T task = create("  Вёрстка лендинга ", COURSE, DEADLINE);

        assertThat(task.getTitle()).isEqualTo("Вёрстка лендинга");
        assertThat(task.getAuthorId()).isEqualTo(expectedAuthor());
        assertThat(task.isAuthoredBy(expectedAuthor())).isTrue();
        assertThat(task.getCourseOfferingId()).isEqualTo(COURSE);
        assertThat(task.getCreatedAt()).isEqualTo(NOW);
    }

    @Test
    void should_rejectTitle_when_blank() {
        assertThatThrownBy(() -> create(" ", COURSE, DEADLINE)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_rejectTitle_when_longerThanColumn() {
        String title = "x".repeat(Task.TITLE_MAX_LENGTH + 1);

        assertThatThrownBy(() -> create(title, COURSE, DEADLINE)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_rejectDeadline_when_notAfterCreation() {
        assertThatThrownBy(() -> create("Задача", COURSE, NOW))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("deadline");
    }

    @Test
    void should_assignExpectedStudentsInTodo_when_created() {
        T task = valid();

        assertThat(task.getAssignments())
                .extracting(TaskAssignment::getStudentId)
                .containsExactlyElementsOf(expectedAssignees());
        assertThat(task.getAssignments()).allSatisfy(a -> {
            assertThat(a.getStatus()).isEqualTo(TaskStatus.TODO);
            assertThat(a.getTask()).isSameAs(task);
            assertThat(a.getCreatedAt()).isEqualTo(NOW);
        });
    }

    @Test
    void should_reachDoneInStepsDependingOnReview_when_advanced() {
        TaskAssignment assignment = valid().getAssignments().getFirst();
        int steps = 0;
        while (!assignment.isDone()) {
            assignment.advance();
            steps++;
        }

        assertThat(steps).isEqualTo(expectedReview() ? 3 : 2);
        assertThatThrownBy(assignment::advance).isInstanceOf(IllegalStatusTransitionException.class);
    }

    @Test
    void should_allowSubmittingOnlyWhenReviewed_when_movingFromInProgress() {
        TaskAssignment assignment = valid().getAssignments().getFirst();
        assignment.advance();

        if (expectedReview()) {
            assertThat(assignment.moveTo(TaskStatus.SUBMITTED)).isEqualTo(TaskStatus.SUBMITTED);
        } else {
            assertThatThrownBy(() -> assignment.moveTo(TaskStatus.SUBMITTED))
                    .isInstanceOf(IllegalStatusTransitionException.class);
            assertThat(assignment.getStatus()).isEqualTo(TaskStatus.IN_PROGRESS);
        }
    }

    @Test
    void should_findOnlyAssignedStudents_when_lookingUpAssignment() {
        T task = valid();

        assertThat(task.findAssignment(expectedAssignees().getFirst())).isPresent();
        assertThat(task.findAssignment(999L)).isEmpty();
    }

    @Test
    void should_beOverdueOnlyAfterDeadline_when_checked() {
        T task = valid();

        assertThat(task.isOverdueAt(DEADLINE)).isFalse();
        assertThat(task.isOverdueAt(DEADLINE.plusSeconds(1))).isTrue();
    }

    @Test
    void should_notExposeMutableAssignments_when_read() {
        T task = valid();

        assertThatThrownBy(() -> task.getAssignments().clear()).isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void should_renameAndDescribe_when_valid() {
        T task = valid();

        task.rename("Новая задача");
        task.describe("  Подробности  ");

        assertThat(task.getTitle()).isEqualTo("Новая задача");
        assertThat(task.getDescription()).isEqualTo("Подробности");
        assertThatCode(() -> task.describe(null)).doesNotThrowAnyException();
        assertThat(task.getDescription()).isNull();
    }
}
