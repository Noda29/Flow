package app.flow.notes.infra;

import app.flow.notes.domain.NoteSearch;
import app.flow.notes.domain.NoteSummary;
import java.sql.SQLException;
import java.util.Arrays;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Substring search over {@code title || ' ' || content}, the exact expression of the trigram index, so PostgreSQL
 * can use it. {@code %} and {@code _} typed by the user are escaped: they are text, not wildcards.
 */
@Repository
class JdbcNoteSearch implements NoteSearch {

    static final int PREVIEW_LENGTH = 160;

    private static final String FILTER = """
            FROM notes
            WHERE owner_id = :ownerId
              AND (CAST(:pattern AS text) IS NULL
                   OR (title || ' ' || coalesce(content, '')) ILIKE CAST(:pattern AS text) ESCAPE '\\')
              AND (CAST(:tag AS text) IS NULL
                   OR EXISTS (SELECT 1 FROM note_tags nt WHERE nt.note_id = notes.id AND nt.tag = CAST(:tag AS text)))
            """;

    private final JdbcClient jdbc;

    JdbcNoteSearch(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<NoteSummary> find(Long ownerId, String text, String tag, int page, int size) {
        return jdbc.sql("SELECT id, title, left(coalesce(content, ''), :preview) AS preview, course_offering_id, "
                        + "pinned, updated_at, (SELECT coalesce(array_agg(nt.tag ORDER BY nt.tag), '{}') FROM note_tags nt "
                        + "WHERE nt.note_id = notes.id) AS tags " + FILTER
                        + "ORDER BY pinned DESC, updated_at DESC, id DESC LIMIT :size OFFSET :offset")
                .param("ownerId", ownerId)
                .param("pattern", pattern(text))
                .param("tag", tag)
                .param("preview", PREVIEW_LENGTH)
                .param("size", size)
                .param("offset", (long) page * size)
                .query((rs, n) -> new NoteSummary(
                        rs.getLong("id"),
                        rs.getString("title"),
                        rs.getString("preview"),
                        rs.getObject("course_offering_id", Long.class),
                        rs.getBoolean("pinned"),
                        tags(rs.getArray("tags")),
                        rs.getTimestamp("updated_at").toInstant()))
                .list();
    }

    @Override
    public long count(Long ownerId, String text, String tag) {
        return jdbc.sql("SELECT count(*) " + FILTER)
                .param("ownerId", ownerId)
                .param("pattern", pattern(text))
                .param("tag", tag)
                .query(Long.class)
                .single();
    }

    private static List<String> tags(java.sql.Array array) throws SQLException {
        return Arrays.asList((String[]) array.getArray());
    }

    static String pattern(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        String escaped = text.strip().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
