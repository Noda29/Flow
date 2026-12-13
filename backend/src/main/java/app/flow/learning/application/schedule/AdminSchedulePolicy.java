package app.flow.learning.application.schedule;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import java.util.Set;
import org.springframework.stereotype.Component;

/** An administrator may look at any group, but must say which one (the whole college is not a useful view). */
@Component
class AdminSchedulePolicy implements ScheduleScopePolicy {

    @Override
    public Role role() {
        return Role.ADMIN;
    }

    @Override
    public ScheduleScope resolve(UserView viewer, Long requestedGroupId) {
        if (requestedGroupId == null) {
            throw new IllegalArgumentException("groupId is required for an administrator");
        }
        return ScheduleScope.groups(Set.of(requestedGroupId));
    }

    /** An administrator may open any course; there is no default view to fall back to. */
    @Override
    public ScheduleScope courseScope(UserView viewer, Long courseGroupId) {
        return ScheduleScope.groups(Set.of(courseGroupId));
    }
}
