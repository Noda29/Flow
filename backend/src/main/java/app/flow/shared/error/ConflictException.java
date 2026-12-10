package app.flow.shared.error;

/** Request conflicts with the current state (e.g. email already taken). Mapped to HTTP 409. */
public class ConflictException extends RuntimeException {

    public ConflictException(String message) {
        super(message);
    }
}
