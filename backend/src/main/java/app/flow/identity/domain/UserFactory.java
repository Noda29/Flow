package app.flow.identity.domain;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Factory: turns a {@link Role} plus a {@link UserDraft} into the matching {@link User} subtype.
 *
 * <p>Each role is registered once with its own creator, so callers never switch on the role. A new role means one
 * new entry here (and a new subtype), not edits scattered across services. Fields that the role does not use must be
 * absent: silently dropping them would hide client mistakes.
 */
public class UserFactory {

    private final Map<Role, Function<UserDraft, User>> creators = new EnumMap<>(Role.class);

    public UserFactory() {
        creators.put(Role.STUDENT, draft -> {
            requireAbsent(draft.department(), "department", Role.STUDENT);
            return new Student(
                    draft.email(), draft.passwordHash(), draft.fullName(), draft.groupId(), draft.createdAt());
        });
        creators.put(Role.TEACHER, draft -> {
            requireAbsent(draft.groupId(), "groupId", Role.TEACHER);
            return new Teacher(
                    draft.email(), draft.passwordHash(), draft.fullName(), draft.department(), draft.createdAt());
        });
        creators.put(Role.CURATOR, draft -> {
            requireAbsent(draft.groupId(), "groupId", Role.CURATOR);
            return new Curator(
                    draft.email(), draft.passwordHash(), draft.fullName(), draft.department(), draft.createdAt());
        });
        creators.put(Role.ADMIN, draft -> {
            requireAbsent(draft.groupId(), "groupId", Role.ADMIN);
            requireAbsent(draft.department(), "department", Role.ADMIN);
            return new Admin(draft.email(), draft.passwordHash(), draft.fullName(), draft.createdAt());
        });
    }

    public User create(Role role, UserDraft draft) {
        Objects.requireNonNull(role, "role must not be null");
        Objects.requireNonNull(draft, "draft must not be null");
        Function<UserDraft, User> creator = creators.get(role);
        if (creator == null) {
            throw new IllegalStateException("No creator registered for role " + role);
        }
        return creator.apply(draft);
    }

    private static void requireAbsent(Object value, String field, Role role) {
        if (value != null) {
            throw new IllegalArgumentException(field + " is not allowed for role " + role);
        }
    }
}
