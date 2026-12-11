package app.flow.tasks.application;

import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.shared.error.ForbiddenException;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** The only place where tasks talks to identity, and only through its public application service. */
@Component
public class PeopleGateway {

    private final UserQueryService users;

    PeopleGateway(UserQueryService users) {
        this.users = users;
    }

    /** 404 if the user does not exist. */
    public UserView user(Long userId) {
        return users.getById(userId);
    }

    /** 403 unless the user is a student. */
    public UserView requireStudent(Long userId) {
        UserView user = users.getById(userId);
        if (user.role() != Role.STUDENT) {
            throw new ForbiddenException("Действие доступно только студенту");
        }
        return user;
    }

    public List<Long> studentIdsOfGroup(Long groupId) {
        return users.findStudentIdsOfGroup(groupId);
    }

    /** id → full name for all given users, in one query. */
    public Map<Long, String> namesOf(Collection<Long> userIds) {
        return users.findByIds(Set.copyOf(userIds)).stream()
                .collect(Collectors.toMap(UserView::id, UserView::fullName, (a, b) -> a));
    }
}
