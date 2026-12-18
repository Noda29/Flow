package app.flow.calendar.infra;

import app.flow.calendar.domain.Audience;
import app.flow.calendar.domain.CalendarItem;
import app.flow.calendar.domain.CalendarQueries;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Visibility rules as one SQL filter over {@code v_calendar_items}. A teacher's deadline appears once per assignment
 * in the view, so rows are de-duplicated by (item_type, source_id) in a CTE.
 */
@Repository
class JdbcCalendarQueries implements CalendarQueries {

    // IN () is invalid SQL: an empty set becomes a list with an id that never exists.
    private static final List<Long> NONE = List.of(-1L);

    private static final String VISIBLE = """
            WITH visible AS (
                SELECT DISTINCT ON (item_type, source_id)
                       item_type, source_id, title, subtype, starts_at, ends_at, description, location, topic
                FROM v_calendar_items
                WHERE (item_type = 'LESSON'
                           AND (group_id IN (:lessonGroups) OR (:ownTeaching AND teacher_id = :me)))
                   OR (item_type = 'TASK_DEADLINE' AND (student_id = :me OR author_id = :me))
                   OR (item_type = 'EVENT'
                           AND (author_id = :me
                                OR subtype = 'COLLEGE'
                                OR (subtype = 'GROUP' AND group_id IN (:eventGroups))))
                ORDER BY item_type, source_id)
            """;

    private final JdbcClient jdbc;

    JdbcCalendarQueries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<CalendarItem> itemsBetween(Audience audience, Instant from, Instant to) {
        return bind(jdbc.sql(VISIBLE + """
                        SELECT * FROM visible
                        WHERE starts_at < :to AND ends_at >= :from
                        ORDER BY starts_at, item_type, source_id
                        """), audience)
                .param("from", Timestamp.from(from))
                .param("to", Timestamp.from(to))
                .query(JdbcCalendarQueries::item)
                .list();
    }

    @Override
    public List<CalendarItem> upcoming(Audience audience, Instant from, int limit) {
        return bind(jdbc.sql(VISIBLE + """
                        SELECT * FROM visible
                        WHERE starts_at >= :from
                        ORDER BY starts_at, item_type, source_id
                        LIMIT :limit
                        """), audience)
                .param("from", Timestamp.from(from))
                .param("limit", limit)
                .query(JdbcCalendarQueries::item)
                .list();
    }

    private static JdbcClient.StatementSpec bind(JdbcClient.StatementSpec sql, Audience audience) {
        return sql.param("me", audience.userId())
                .param("ownTeaching", audience.seesOwnTeaching())
                .param("lessonGroups", orNone(audience.lessonGroupIds()))
                .param("eventGroups", orNone(audience.eventGroupIds()));
    }

    private static List<Long> orNone(Set<Long> ids) {
        return ids.isEmpty() ? NONE : List.copyOf(ids);
    }

    private static CalendarItem item(ResultSet rs, int row) throws SQLException {
        return new CalendarItem(
                rs.getString("item_type"),
                rs.getLong("source_id"),
                rs.getString("title"),
                rs.getString("subtype"),
                rs.getTimestamp("starts_at").toInstant(),
                rs.getTimestamp("ends_at").toInstant(),
                rs.getString("description"),
                rs.getString("location"),
                rs.getString("topic"));
    }
}
