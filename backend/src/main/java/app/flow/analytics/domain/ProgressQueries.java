package app.flow.analytics.domain;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.List;

/**
 * Read-only analytics over tasks and courses (port; native SQL in {@code analytics.infra}). Days, weeks and months
 * are local to {@code zone}; weeks start on Monday.
 */
public interface ProgressQueries {

    MonthProgress monthProgress(Long studentId, YearMonth month, ZoneId zone);

    /** Seven entries, Monday to Sunday, including days without deadlines. */
    List<DayLoad> weekLoad(Long studentId, LocalDate monday, ZoneId zone);

    /** One entry per week from {@code firstMonday} to {@code lastMonday}, empty weeks included. */
    List<WeekTrend> weeklyTrend(Long studentId, LocalDate firstMonday, LocalDate lastMonday, ZoneId zone);

    /** Every course of the group, ordered by subject name. */
    List<CourseProgress> courseProgress(Long studentId, Long groupId);
}
