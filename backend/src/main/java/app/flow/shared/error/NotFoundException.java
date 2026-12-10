package app.flow.shared.error;

/** Requested resource does not exist. Mapped to HTTP 404 by the global exception handler. */
public class NotFoundException extends RuntimeException {

    public NotFoundException(String message) {
        super(message);
    }
}
