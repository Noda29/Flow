package app.flow.calendar.application;

import app.flow.calendar.domain.Audience;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.CourseQueryService;
import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/** Works out a user's {@link Audience} from their role: one entry per role in a table, not a switch. */
@Component
public class AudienceResolver {

    private final UserQueryService users;
    private final Map<Role, Function<UserView, Audience>> byRole = new EnumMap<>(Role.class);

    AudienceResolver(UserQueryService users, CourseQueryService courses) {
        this.users = users;
        byRole.put(
                Role.STUDENT,
                u -> new Audience(u.id(), Set.of(u.groupId()), Set.of(u.groupId()), false, Set.of(), false));
        byRole.put(Role.TEACHER, u -> {
            Set<Long> taught = courses.groupIdsTaughtBy(u.id());
            return new Audience(u.id(), Set.of(), taught, true, taught, false);
        });
        byRole.put(Role.CURATOR, u -> {
            Set<Long> curated = courses.groupIdsCuratedBy(u.id());
            return new Audience(u.id(), curated, curated, false, curated, false);
        });
        byRole.put(Role.ADMIN, u -> new Audience(u.id(), Set.of(), Set.of(), false, Set.of(), true));
    }

    public Audience of(Long userId) {
        UserView user = users.getById(userId);
        return byRole.get(user.role()).apply(user);
    }
}
