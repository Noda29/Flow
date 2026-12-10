package app.flow.shared.error;

/** The caller could not be authenticated. Mapped to HTTP 401 by the global exception handler. */
public class AuthenticationFailedException extends RuntimeException {

    public AuthenticationFailedException(String message) {
        super(message);
    }
}
