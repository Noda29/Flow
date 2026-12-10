package app.flow.identity.application;

import app.flow.identity.domain.Role;
import app.flow.identity.domain.User;

/**
 * Read-only snapshot of a user handed to the api layer and to other modules, so nobody outside identity touches
 * entities. {@code groupId} is set only for students.
 */
public record UserView(Long id, String email, String fullName, Role role, Long groupId) {

    public static UserView of(User user) {
        return new UserView(user.getId(), user.getEmail(), user.getFullName(), user.role(), user.studyGroupId());
    }
}
