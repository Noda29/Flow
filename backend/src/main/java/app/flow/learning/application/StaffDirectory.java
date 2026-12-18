package app.flow.learning.application;

import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/**
 * The only place where learning talks to identity, and only through its public application service. Keeps the
 * cross-module dependency one-way (learning → identity) and easy to find.
 */
@Component
public class StaffDirectory {

    private final UserQueryService userQueryService;

    StaffDirectory(UserQueryService userQueryService) {
        this.userQueryService = userQueryService;
    }

    public UserView user(Long userId) {
        return userQueryService.getById(userId);
    }

    /** Throws 404 if the user does not exist and 400 if the user has another role. */
    public UserView requireRole(Long userId, Role expected, String roleNameRu) {
        UserView user = userQueryService.getById(userId);
        if (user.role() != expected) {
            throw new IllegalArgumentException("Пользователь " + userId + " не " + roleNameRu);
        }
        return user;
    }

    /** Ids of the students who are in the group now. */
    public List<Long> studentIdsOfGroup(Long groupId) {
        return userQueryService.findStudentIdsOfGroup(groupId);
    }

    public boolean hasStudentsInGroup(Long groupId) {
        return userQueryService.hasStudentsInGroup(groupId);
    }

    /** id → full name for all given users, in one query. */
    public Map<Long, String> namesOf(Collection<Long> userIds) {
        return userQueryService.findByIds(Set.copyOf(userIds)).stream()
                .collect(Collectors.toMap(UserView::id, UserView::fullName, (a, b) -> a));
    }

    public static <T> Set<Long> teacherIds(Collection<T> items, Function<T, Long> teacherId) {
        return items.stream().map(teacherId).collect(Collectors.toSet());
    }
}
