package app.flow.tasks.domain;

/**
 * State of one task assignment (State pattern: every constant decides on its own where it may go next).
 *
 * <p>{@code reviewRequired} comes from the task subtype: a teacher checks teacher and group tasks
 * ({@code IN_PROGRESS → SUBMITTED → DONE}), while a personal task is simply finished ({@code IN_PROGRESS → DONE}).
 *
 * <p><b>The same matrix lives in the database</b> ({@code task_status_transition_allowed} in V5). Change both in one
 * pull request: new enum logic + a new Flyway migration + {@code TaskStatusTransitionIT}, which compares them for
 * every pair of statuses.
 */
public enum TaskStatus {
    /** «Не начато». Every assignment starts here. */
    TODO {
        @Override
        public boolean canTransitionTo(TaskStatus target, boolean reviewRequired) {
            return target == IN_PROGRESS;
        }

        @Override
        public TaskStatus next(boolean reviewRequired) {
            return IN_PROGRESS;
        }
    },

    /** «В процессе». */
    IN_PROGRESS {
        @Override
        public boolean canTransitionTo(TaskStatus target, boolean reviewRequired) {
            return target == next(reviewRequired);
        }

        @Override
        public TaskStatus next(boolean reviewRequired) {
            return reviewRequired ? SUBMITTED : DONE;
        }
    },

    /** «На проверке». Only reachable when the task is reviewed by a teacher. */
    SUBMITTED {
        @Override
        public boolean canTransitionTo(TaskStatus target, boolean reviewRequired) {
            // Accepted by the teacher, or sent back for rework.
            return reviewRequired && (target == DONE || target == IN_PROGRESS);
        }

        @Override
        public TaskStatus next(boolean reviewRequired) {
            if (!reviewRequired) {
                throw new IllegalStatusTransitionException(this, DONE);
            }
            return DONE;
        }
    },

    /** «Готово». Final state. */
    DONE {
        @Override
        public boolean canTransitionTo(TaskStatus target, boolean reviewRequired) {
            return false;
        }

        @Override
        public TaskStatus next(boolean reviewRequired) {
            throw new IllegalStatusTransitionException(this, this);
        }
    };

    public abstract boolean canTransitionTo(TaskStatus target, boolean reviewRequired);

    /** The step forward on the main path ("Взять в работу", "Сдать", "Принять"). */
    public abstract TaskStatus next(boolean reviewRequired);

    /** Returns {@code target} if the move is allowed, otherwise throws {@link IllegalStatusTransitionException}. */
    public TaskStatus transitionTo(TaskStatus target, boolean reviewRequired) {
        if (target == null || !canTransitionTo(target, reviewRequired)) {
            throw new IllegalStatusTransitionException(this, target);
        }
        return target;
    }

    public boolean isFinal() {
        return this == DONE;
    }
}
