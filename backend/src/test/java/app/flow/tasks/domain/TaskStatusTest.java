package app.flow.tasks.domain;

import static app.flow.tasks.domain.TaskStatus.DONE;
import static app.flow.tasks.domain.TaskStatus.IN_PROGRESS;
import static app.flow.tasks.domain.TaskStatus.SUBMITTED;
import static app.flow.tasks.domain.TaskStatus.TODO;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class TaskStatusTest {

    /** The agreed matrix, written out by hand: "from → to (reviewRequired)". Everything else is forbidden. */
    private static final Set<String> ALLOWED = Set.of(
            "TODO→IN_PROGRESS (true)",
            "TODO→IN_PROGRESS (false)",
            "IN_PROGRESS→SUBMITTED (true)",
            "IN_PROGRESS→DONE (false)",
            "SUBMITTED→DONE (true)",
            "SUBMITTED→IN_PROGRESS (true)");

    static List<Arguments> allTransitions() {
        List<Arguments> all = new ArrayList<>();
        for (TaskStatus from : TaskStatus.values()) {
            for (TaskStatus to : TaskStatus.values()) {
                all.add(Arguments.of(from, to, true));
                all.add(Arguments.of(from, to, false));
            }
        }
        return all;
    }

    @ParameterizedTest(name = "{0} → {1}, review={2}")
    @MethodSource("allTransitions")
    void should_matchAgreedMatrix_when_checkingAnyTransition(TaskStatus from, TaskStatus to, boolean review) {
        boolean expected = ALLOWED.contains(from + "→" + to + " (" + review + ")");

        assertThat(from.canTransitionTo(to, review)).isEqualTo(expected);
    }

    @Test
    void should_walkTodoInProgressSubmittedDone_when_reviewRequired() {
        assertThat(TODO.next(true)).isEqualTo(IN_PROGRESS);
        assertThat(IN_PROGRESS.next(true)).isEqualTo(SUBMITTED);
        assertThat(SUBMITTED.next(true)).isEqualTo(DONE);
    }

    @Test
    void should_skipSubmitted_when_noReview() {
        assertThat(TODO.next(false)).isEqualTo(IN_PROGRESS);
        assertThat(IN_PROGRESS.next(false)).isEqualTo(DONE);
    }

    @Test
    void should_agreeWithMatrix_when_takingNextStep() {
        for (TaskStatus status : List.of(TODO, IN_PROGRESS, SUBMITTED)) {
            assertThat(status.canTransitionTo(status.next(true), true)).isTrue();
        }
        for (TaskStatus status : List.of(TODO, IN_PROGRESS)) {
            assertThat(status.canTransitionTo(status.next(false), false)).isTrue();
        }
    }

    @Test
    void should_throw_when_nextFromFinalOrUnreachableState() {
        assertThatThrownBy(() -> DONE.next(true)).isInstanceOf(IllegalStatusTransitionException.class);
        assertThatThrownBy(() -> SUBMITTED.next(false)).isInstanceOf(IllegalStatusTransitionException.class);
    }

    @Test
    void should_returnTarget_when_transitionAllowed() {
        assertThat(SUBMITTED.transitionTo(IN_PROGRESS, true)).isEqualTo(IN_PROGRESS);
    }

    @Test
    void should_throwWithBothStatuses_when_transitionForbidden() {
        assertThatThrownBy(() -> IN_PROGRESS.transitionTo(DONE, true))
                .isInstanceOfSatisfying(IllegalStatusTransitionException.class, ex -> {
                    assertThat(ex.getFrom()).isEqualTo(IN_PROGRESS);
                    assertThat(ex.getTo()).isEqualTo(DONE);
                });
    }

    @Test
    void should_throw_when_targetIsNull() {
        assertThatThrownBy(() -> TODO.transitionTo(null, false)).isInstanceOf(IllegalStatusTransitionException.class);
    }

    @Test
    void should_beFinal_when_onlyDone() {
        assertThat(TaskStatus.values()).filteredOn(TaskStatus::isFinal).containsExactly(DONE);
    }
}
