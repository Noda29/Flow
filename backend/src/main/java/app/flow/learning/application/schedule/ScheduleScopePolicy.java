package app.flow.learning.application.schedule;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;

/**
 * Strategy: decides which part of the timetable a user of one role may see. One implementation per role; Spring
 * injects all of them into {@link ScheduleService}. A new role means a new class, not an edit of the service (OCP).
 */
public interface ScheduleScopePolicy {

    Role role();

    /**
     * @param viewer the current user, loaded from the database
     * @param requestedGroupId optional {@code groupId} from the request ({@code null} = "my default")
     * @throws app.flow.shared.error.ForbiddenException if the viewer may not see the requested group
     */
    ScheduleScope resolve(UserView viewer, Long requestedGroupId);

    /**
     * Scope used to decide whether the viewer may read the content of one course (e.g. its materials): by default the
     * viewer's own default view, so whoever sees the course in "my courses" also sees its content. Never throws for a
     * foreign course: the caller checks {@link ScheduleScope#covers} and answers 403 itself.
     *
     * @param courseGroupId group of the course being opened
     */
    default ScheduleScope courseScope(UserView viewer, Long courseGroupId) {
        return resolve(viewer, null);
    }

    /**
     * Whether this role may see records about other students of a course it can read (e.g. the attendance of the
     * whole group). Staff can; a student reads the course but sees only their own records.
     */
    default boolean seesGroupRecords() {
        return true;
    }
}
