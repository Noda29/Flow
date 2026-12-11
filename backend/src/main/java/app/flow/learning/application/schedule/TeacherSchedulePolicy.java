package app.flow.learning.application.schedule;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.shared.error.ForbiddenException;
import org.springframework.stereotype.Component;

/** A teacher sees their own lessons in every group they teach; group filtering is not offered. */
@Component
class TeacherSchedulePolicy implements ScheduleScopePolicy {

    @Override
    public Role role() {
        return Role.TEACHER;
    }

    @Override
    public ScheduleScope resolve(UserView viewer, Long requestedGroupId) {
        if (requestedGroupId != null) {
            throw new ForbiddenException("Преподаватель видит только своё расписание");
        }
        return ScheduleScope.teacher(viewer.id());
    }
}
