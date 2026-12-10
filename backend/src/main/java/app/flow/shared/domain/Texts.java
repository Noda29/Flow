package app.flow.shared.domain;

/** Invariant helpers for text fields of domain entities. Plain Java, usable from any module's domain. */
public final class Texts {

    private Texts() {}

    /** Trims the value and checks it is non-blank and fits the column; throws {@link IllegalArgumentException}. */
    public static String requireText(String value, String field, int maxLength) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(field + " must not be blank");
        }
        String trimmed = value.strip();
        if (trimmed.length() > maxLength) {
            throw new IllegalArgumentException(field + " must be at most " + maxLength + " characters");
        }
        return trimmed;
    }

    /** Same as {@link #requireText} but {@code null} is allowed and kept as {@code null}. */
    public static String optionalText(String value, String field, int maxLength) {
        return value == null ? null : requireText(value, field, maxLength);
    }
}
