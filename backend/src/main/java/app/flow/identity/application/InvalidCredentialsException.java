package app.flow.identity.application;

import app.flow.shared.error.AuthenticationFailedException;

/**
 * Wrong email or password. The message is deliberately the same for both cases, so a caller cannot learn which
 * emails are registered.
 */
public class InvalidCredentialsException extends AuthenticationFailedException {

    public InvalidCredentialsException() {
        super("Неверный логин или пароль");
    }
}
