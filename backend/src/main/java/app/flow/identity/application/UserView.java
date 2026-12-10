package app.flow.identity.application;

import app.flow.identity.domain.Role;
import app.flow.identity.domain.User;

/** Read-only snapshot of a user handed to the api layer, so controllers never touch entities. */
public record UserView(Long id, String email, String fullName, Role role) {

    public static UserView of(User user) {
        return new UserView(user.getId(), user.getEmail(), user.getFullName(), user.role());
    }
}
