package app.flow.shared.error;

/** The caller is authenticated but may not see or do this. Mapped to HTTP 403. */
public class ForbiddenException extends RuntimeException {

    public ForbiddenException(String message) {
        super(message);
    }
}
