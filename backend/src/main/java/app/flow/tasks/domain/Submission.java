package app.flow.tasks.domain;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * What a student hands in with «Сдать на проверку» (value object): an optional link to the work and an optional comment
 * for the reviewer. Blank text counts as absent. The link must be an absolute {@code http}/{@code https} address, so the
 * reviewer can open it in a browser safely; the same rule is a {@code CHECK} in the database.
 */
public record Submission(String link, String comment) {

    public static final int MAX_LINK_LENGTH = 500;
    public static final int MAX_COMMENT_LENGTH = 1000;

    /** Nothing attached: a plain «Сдать на проверку». */
    public static final Submission NONE = new Submission(null, null);

    public Submission {
        link = blankToNull(link);
        comment = blankToNull(comment);
        if (link != null) {
            requireWebLink(link);
        }
        if (comment != null && comment.length() > MAX_COMMENT_LENGTH) {
            throw new IllegalArgumentException("Комментарий длиннее " + MAX_COMMENT_LENGTH + " символов");
        }
    }

    public boolean isEmpty() {
        return link == null && comment == null;
    }

    private static void requireWebLink(String link) {
        if (link.length() > MAX_LINK_LENGTH) {
            throw new IllegalArgumentException("Ссылка длиннее " + MAX_LINK_LENGTH + " символов");
        }
        URI uri;
        try {
            uri = new URI(link);
        } catch (URISyntaxException ex) {
            throw new IllegalArgumentException("Ссылка на работу должна быть адресом вида https://…");
        }
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!(scheme.equals("http") || scheme.equals("https")) || uri.getHost() == null) {
            throw new IllegalArgumentException("Ссылка на работу должна быть адресом вида https://…");
        }
    }

    private static String blankToNull(String text) {
        if (text == null) {
            return null;
        }
        String trimmed = text.strip();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
