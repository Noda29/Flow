package app.flow.notes.domain;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

/** Tag rules of a note: trimmed, lower-case, unique, at most {@value #MAX_TAGS} of at most 30 characters. */
public final class NoteTags {

    public static final int MAX_TAGS = 5;
    public static final int TAG_MAX_LENGTH = 30;

    private NoteTags() {}

    /** Normalizes one tag; throws {@link IllegalArgumentException} if it is blank or too long. */
    public static String normalizeTag(String tag) {
        if (tag == null || tag.isBlank()) {
            throw new IllegalArgumentException("tag must not be blank");
        }
        String normalized = tag.strip().toLowerCase(Locale.ROOT);
        if (normalized.length() > TAG_MAX_LENGTH) {
            throw new IllegalArgumentException("tag must be at most " + TAG_MAX_LENGTH + " characters");
        }
        return normalized;
    }

    /** Normalizes all tags, dropping duplicates (keeps first); {@code null} means none. */
    public static Set<String> normalize(Collection<String> tags) {
        Set<String> result = new LinkedHashSet<>();
        if (tags != null) {
            for (String tag : tags) {
                result.add(normalizeTag(tag));
            }
        }
        if (result.size() > MAX_TAGS) {
            throw new IllegalArgumentException("a note may have at most " + MAX_TAGS + " tags");
        }
        return result;
    }
}
