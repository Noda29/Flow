package app.flow.identity.api;

import app.flow.identity.application.UserView;

/** Public representation of a user. Never contains the password hash. */
public record UserResponse(Long id, String email, String fullName, String role) {

    static UserResponse from(UserView view) {
        return new UserResponse(
                view.id(), view.email(), view.fullName(), view.role().name());
    }
}
