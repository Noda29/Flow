package app.flow.analytics.infra;

import app.flow.analytics.domain.CourseProgress;
import app.flow.analytics.domain.DayLoad;
import app.flow.analytics.domain.MonthProgress;
import app.flow.analytics.domain.ProgressQueries;
import app.flow.analytics.domain.WeekTrend;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

/**
 * Native SQL for the «Прогресс» screen (read only). Period filters turn local dates into instants with
 * {@code CAST(:from AS date)::timestamp AT TIME ZONE :tz}, so the deadline index can be used; grouping by day or week
 * converts each deadline into local time with {@code deadline AT TIME ZONE :tz}.
 */
@Repository
class JdbcProgressQueries implements ProgressQueries {

    private final JdbcClient jdbc;

    JdbcProgressQueries(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public MonthProgress monthProgress(Long studentId, YearMonth month, ZoneId zone) {
        return jdbc.sql("""
                        WITH due AS (
                            SELECT a.status
                            FROM task_assignments a
                                     JOIN tasks t ON t.id = a.task_id
                            WHERE a.student_id = :studentId
                              AND t.deadline >= CAST(:from AS date)::timestamp AT TIME ZONE :tz
                              AND t.deadline < CAST(:to AS date)::timestamp AT TIME ZONE :tz)
                        SELECT count(*) FILTER (WHERE status = 'DONE') AS done,
                               count(*)                                 AS total
                        FROM due
                        """)
                .param("studentId", studentId)
                .param("from", month.atDay(1))
                .param("to", month.plusMonths(1).atDay(1))
                .param("tz", zone.getId())
                .query((rs, n) -> new MonthProgress(month, rs.getInt("done"), rs.getInt("total")))
                .single();
    }

    @Override
    public List<DayLoad> weekLoad(Long studentId, LocalDate monday, ZoneId zone) {
        return jdbc.sql("""
                        WITH days AS (
                            SELECT CAST(d AS date) AS day
                            FROM generate_series(CAST(:monday AS date), CAST(:monday AS date) + 6, INTERVAL '1 day') d),
                             due AS (
                                 SELECT CAST(t.deadline AT TIME ZONE :tz AS date) AS day,
                                        count(*)                                  AS n
                                 FROM task_assignments a
                                          JOIN tasks t ON t.id = a.task_id
                                 WHERE a.student_id = :studentId
                                   AND t.deadline >= CAST(:monday AS date)::timestamp AT TIME ZONE :tz
                                   AND t.deadline < (CAST(:monday AS date) + 7)::timestamp AT TIME ZONE :tz
                                 GROUP BY 1)
                        SELECT d.day, coalesce(due.n, 0) AS due
                        FROM days d
                                 LEFT JOIN due ON due.day = d.day
                        ORDER BY d.day
                        """)
                .param("studentId", studentId)
                .param("monday", monday)
                .param("tz", zone.getId())
                .query((rs, n) -> new DayLoad(rs.getObject("day", LocalDate.class), rs.getInt("due")))
                .list();
    }

    /**
     * "On time" comes from {@code v_task_features.missed_deadline = 0}, the same definition the risk model learns,
     * so the screen and the model never disagree about what "late" means.
     */
    @Override
    public List<WeekTrend> weeklyTrend(Long studentId, LocalDate firstMonday, LocalDate lastMonday, ZoneId zone) {
        return jdbc.sql("""
                        WITH weeks AS (
                            SELECT CAST(w AS date) AS week_start
                            FROM generate_series(CAST(:first AS date), CAST(:last AS date), INTERVAL '7 days') w),
                             due AS (
                                 SELECT CAST(date_trunc('week', f.deadline AT TIME ZONE :tz) AS date) AS week_start,
                                        count(*)                                                       AS due,
                                        count(*) FILTER (WHERE f.missed_deadline = 0)                  AS on_time
                                 FROM v_task_features f
                                 WHERE f.student_id = :studentId
                                   AND f.deadline >= CAST(:first AS date)::timestamp AT TIME ZONE :tz
                                   AND f.deadline < (CAST(:last AS date) + 7)::timestamp AT TIME ZONE :tz
                                 GROUP BY 1),
                             filled AS (
                                 SELECT w.week_start,
                                        coalesce(d.due, 0)     AS due,
                                        coalesce(d.on_time, 0) AS on_time
                                 FROM weeks w
                                          LEFT JOIN due d ON d.week_start = w.week_start)
                        SELECT week_start,
                               due,
                               on_time,
                               -- count() is bigint and sum() of it numeric: cast to int for the Java record.
                               CAST(sum(on_time) OVER (ORDER BY week_start) AS int)           AS cumulative_on_time,
                               CAST(on_time - lag(on_time) OVER (ORDER BY week_start) AS int) AS change_from_previous
                        FROM filled
                        ORDER BY week_start
                        """)
                .param("studentId", studentId)
                .param("first", firstMonday)
                .param("last", lastMonday)
                .param("tz", zone.getId())
                .query((rs, n) -> new WeekTrend(
                        rs.getObject("week_start", LocalDate.class),
                        rs.getInt("due"),
                        rs.getInt("on_time"),
                        rs.getInt("cumulative_on_time"),
                        rs.getObject("change_from_previous", Integer.class)))
                .list();
    }

    @Override
    public List<CourseProgress> courseProgress(Long studentId, Long groupId) {
        return jdbc.sql("""
                        WITH course_work AS (
                            SELECT t.course_offering_id AS course_id,
                                   a.student_id,
                                   a.status,
                                   a.score / t.max_score AS score_ratio
                            FROM tasks t
                                     JOIN task_assignments a ON a.task_id = t.id
                                     JOIN course_offerings c ON c.id = t.course_offering_id
                            WHERE c.group_id = :groupId
                              AND t.kind <> 'PERSONAL'),
                             per_student AS (
                                 SELECT course_id,
                                        student_id,
                                        count(*)                                 AS total,
                                        count(*) FILTER (WHERE status = 'DONE')  AS done,
                                        avg(score_ratio)                         AS score_ratio
                                 FROM course_work
                                 GROUP BY course_id, student_id),
                             group_average AS (
                                 SELECT course_id, avg(score_ratio) AS score_ratio
                                 FROM per_student
                                 GROUP BY course_id)
                        SELECT c.id                                    AS course_id,
                               s.name                                  AS subject_name,
                               coalesce(me.total, 0)                   AS total,
                               coalesce(me.done, 0)                    AS done,
                               round(me.score_ratio * 100, 2)          AS my_score_percent,
                               round(ga.score_ratio * 100, 2)          AS group_score_percent
                        FROM course_offerings c
                                 JOIN subjects s ON s.id = c.subject_id
                                 LEFT JOIN per_student me ON me.course_id = c.id AND me.student_id = :studentId
                                 LEFT JOIN group_average ga ON ga.course_id = c.id
                        WHERE c.group_id = :groupId
                        ORDER BY s.name, c.id
                        """)
                .param("studentId", studentId)
                .param("groupId", groupId)
                .query((rs, n) -> new CourseProgress(
                        rs.getLong("course_id"),
                        rs.getString("subject_name"),
                        rs.getInt("total"),
                        rs.getInt("done"),
                        rs.getBigDecimal("my_score_percent"),
                        rs.getBigDecimal("group_score_percent")))
                .list();
    }
}
