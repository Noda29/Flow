package app.flow.learning.application.schedule;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.shared.error.ForbiddenException;
import java.util.Set;
import org.springframework.stereotype.Component;

/** A student sees only their own group. */
@Component
class StudentSchedulePolicy implements ScheduleScopePolicy {

    @Override
    public Role role() {
        return Role.STUDENT;
    }

    @Override
    public ScheduleScope resolve(UserView viewer, Long requestedGroupId) {
        Long ownGroup = viewer.groupId();
        if (requestedGroupId != null && !requestedGroupId.equals(ownGroup)) {
            throw new ForbiddenException("Студент видит только расписание своей группы");
        }
        return ScheduleScope.groups(Set.of(ownGroup));
    }

    /** Classmates' attendance is personal data: a student sees only their own. */
    @Override
    public boolean seesGroupRecords() {
        return false;
    }
}
