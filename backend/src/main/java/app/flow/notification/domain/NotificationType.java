package app.flow.notification.domain;

/** What a notification is about. The list is repeated in the {@code chk_notifications_type} CHECK of the table. */
public enum NotificationType {
    NEW_TASK,
    WORK_SUBMITTED,
    WORK_ACCEPTED,
    WORK_RETURNED,
    HIGH_RISK,
    /** The teacher scored the student's accepted work. */
    TASK_GRADED(true),
    /** Less than a day is left until the deadline of open work; at most one per student and task. */
    DEADLINE_SOON(true),
    /** A direct message arrived; at most one unread per chat. */
    NEW_MESSAGE,
    /** Somebody commented on the user's post; at most one unread per post. */
    NEW_COMMENT;

    private final boolean requiresTask;

    NotificationType() {
        this(false);
    }

    NotificationType(boolean requiresTask) {
        this.requiresTask = requiresTask;
    }

    /** Whether a notification of this type must name its task (checked in the entity and by a CHECK). */
    public boolean requiresTask() {
        return requiresTask;
    }
}
