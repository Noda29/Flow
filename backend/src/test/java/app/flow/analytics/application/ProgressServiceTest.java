package app.flow.analytics.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.analytics.domain.DayLoad;
import app.flow.analytics.domain.MonthProgress;
import app.flow.analytics.domain.ProgressQueries;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.shared.error.ForbiddenException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ProgressServiceTest {

    private static final ZoneId BISHKEK = ZoneId.of("Asia/Bishkek");
    // 31 Dec 2025, 20:00 UTC = 1 Jan 2026, 02:00 in Bishkek (a Thursday): "today" must be the local date.
    private static final Instant NOW = Instant.parse("2025-12-31T20:00:00Z");
    private static final long STUDENT = 7L;

    private final ProgressQueries queries = mock(ProgressQueries.class);
    private final UserQueryService users = mock(UserQueryService.class);
    private final ProgressService service =
            new ProgressService(queries, users, Clock.fixed(NOW, ZoneOffset.UTC), BISHKEK);

    @BeforeEach
    void setUp() {
        when(users.getById(STUDENT)).thenReturn(new UserView(STUDENT, "s@flow.kg", "Анна", Role.STUDENT, 11L));
    }

    @Test
    void should_useLocalMonth_when_monthNotGiven() {
        YearMonth january = YearMonth.of(2026, 1);
        when(queries.monthProgress(STUDENT, january, BISHKEK)).thenReturn(new MonthProgress(january, 1, 2));

        assertThat(service.month(STUDENT, null).month()).isEqualTo(january);
    }

    @Test
    void should_startWeekOnLocalMonday_when_dateNotGiven() {
        LocalDate monday = LocalDate.of(2025, 12, 29);
        when(queries.weekLoad(STUDENT, monday, BISHKEK))
                .thenReturn(List.of(new DayLoad(monday, 2), new DayLoad(monday.plusDays(2), 3)));

        WeekLoadView week = service.week(STUDENT, null);

        assertThat(week.weekStart()).isEqualTo(monday);
        assertThat(week.total()).isEqualTo(5);
    }

    @Test
    void should_askForWeeksEndingWithCurrentOne_when_trendRequested() {
        service.trend(STUDENT, 3);

        verify(queries).weeklyTrend(STUDENT, LocalDate.of(2025, 12, 15), LocalDate.of(2025, 12, 29), BISHKEK);
    }

    @Test
    void should_reject_when_trendLengthOutOfRange() {
        assertThatThrownBy(() -> service.trend(STUDENT, 0)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.trend(STUDENT, ProgressService.MAX_TREND_WEEKS + 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_useStudentsGroup_when_listingCourses() {
        service.courses(STUDENT);

        verify(queries).courseProgress(STUDENT, 11L);
    }

    @Test
    void should_refuse_when_userIsNotStudent() {
        when(users.getById(3L)).thenReturn(new UserView(3L, "t@flow.kg", "Преподаватель", Role.TEACHER, null));

        assertThatThrownBy(() -> service.courses(3L)).isInstanceOf(ForbiddenException.class);
        verify(queries, never()).courseProgress(any(), any());
    }
}
