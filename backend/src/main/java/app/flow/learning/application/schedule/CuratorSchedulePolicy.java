package app.flow.learning.application.schedule;

import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.shared.error.ForbiddenException;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** A curator views (read-only) the groups they curate: all of them by default, or one of them. */
@Component
class CuratorSchedulePolicy implements ScheduleScopePolicy {

    private final StudyGroupRepository groups;

    CuratorSchedulePolicy(StudyGroupRepository groups) {
        this.groups = groups;
    }

    @Override
    public Role role() {
        return Role.CURATOR;
    }

    @Override
    public ScheduleScope resolve(UserView viewer, Long requestedGroupId) {
        Set<Long> curated = groups.findByCuratorId(viewer.id()).stream()
                .map(StudyGroup::getId)
                .collect(Collectors.toSet());
        if (requestedGroupId == null) {
            return ScheduleScope.groups(curated);
        }
        if (!curated.contains(requestedGroupId)) {
            throw new ForbiddenException("Куратор видит расписание только своих групп");
        }
        return ScheduleScope.groups(Set.of(requestedGroupId));
    }
}
