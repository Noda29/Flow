package app.flow.analytics.application;

import app.flow.analytics.domain.CourseProgress;
import app.flow.analytics.domain.DayLoad;
import app.flow.analytics.domain.MonthProgress;
import app.flow.analytics.domain.ProgressQueries;
import app.flow.analytics.domain.WeekTrend;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.shared.error.ForbiddenException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * «Прогресс» of the current student. Resolves "this month / this week" in the college time zone with the injected
 * clock, so the SQL never depends on the server's notion of now.
 */
@Service
public class ProgressService {

    static final int MAX_TREND_WEEKS = 26;

    private final ProgressQueries queries;
    private final UserQueryService users;
    private final Clock clock;
    private final ZoneId zone;

    public ProgressService(ProgressQueries queries, UserQueryService users, Clock clock, ZoneId zone) {
        this.queries = queries;
        this.users = users;
        this.clock = clock;
        this.zone = zone;
    }

    /** {@code month == null} means the current month. */
    @Transactional(readOnly = true)
    public MonthProgress month(Long studentId, YearMonth month) {
        requireStudent(studentId);
        return queries.monthProgress(studentId, month == null ? YearMonth.now(clock.withZone(zone)) : month, zone);
    }

    /** The week (Monday to Sunday) containing {@code date}; {@code null} means today. */
    @Transactional(readOnly = true)
    public WeekLoadView week(Long studentId, LocalDate date) {
        requireStudent(studentId);
        LocalDate monday = mondayOf(date == null ? today() : date);
        List<DayLoad> days = queries.weekLoad(studentId, monday, zone);
        return new WeekLoadView(monday, days.stream().mapToInt(DayLoad::due).sum(), days);
    }

    /** The last {@code weeks} weeks up to and including the current one, oldest first. */
    @Transactional(readOnly = true)
    public List<WeekTrend> trend(Long studentId, int weeks) {
        if (weeks < 1 || weeks > MAX_TREND_WEEKS) {
            throw new IllegalArgumentException("weeks must be between 1 and " + MAX_TREND_WEEKS);
        }
        requireStudent(studentId);
        LocalDate last = mondayOf(today());
        return queries.weeklyTrend(studentId, last.minusWeeks(weeks - 1L), last, zone);
    }

    @Transactional(readOnly = true)
    public List<CourseProgress> courses(Long studentId) {
        UserView student = requireStudent(studentId);
        return queries.courseProgress(studentId, student.groupId());
    }

    private UserView requireStudent(Long userId) {
        UserView user = users.getById(userId);
        if (user.role() != Role.STUDENT) {
            throw new ForbiddenException("Раздел «Прогресс» доступен студентам");
        }
        return user;
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(zone));
    }

    private static LocalDate mondayOf(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }
}
