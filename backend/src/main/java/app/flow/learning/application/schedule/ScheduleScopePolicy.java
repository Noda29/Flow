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
}
