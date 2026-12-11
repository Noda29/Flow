package app.flow.tasks.domain;

/** A status change that {@link TaskStatus} does not allow. The application layer turns it into HTTP 409. */
public class IllegalStatusTransitionException extends IllegalStateException {

    private final TaskStatus from;
    private final TaskStatus to;

    public IllegalStatusTransitionException(TaskStatus from, TaskStatus to) {
        super("Нельзя перевести задачу из статуса " + from + " в " + to);
        this.from = from;
        this.to = to;
    }

    public TaskStatus getFrom() {
        return from;
    }

    public TaskStatus getTo() {
        return to;
    }
}
