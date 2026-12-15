package app.flow.dashboard.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.flow.analytics.application.ProgressService;
import app.flow.analytics.domain.MonthProgress;
import app.flow.assistant.application.AssistantService;
import app.flow.assistant.domain.RiskScore;
import app.flow.assistant.domain.ScorerKind;
import app.flow.assistant.domain.StoredRisk;
import app.flow.calendar.application.CalendarService;
import app.flow.community.application.ChatView;
import app.flow.community.application.CommunityService;
import app.flow.community.domain.ChatKind;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.schedule.ScheduleService;
import app.flow.learning.application.schedule.ScheduleView;
import app.flow.learning.domain.SchedulePeriod;
import app.flow.notification.application.NotificationService;
import app.flow.shared.application.PageResult;
import app.flow.tasks.application.TaskQueryService;
import java.time.Instant;
import java.time.YearMonth;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.Test;

/** Unit test of the main screen: which blocks a role gets and how the facade trims and counts what it receives. */
class DashboardFacadeTest {

    private static final long USER = 1L;
    private static final Instant NOW = Instant.parse("2026-12-14T03:00:00Z");

    private final UserQueryService users = mock(UserQueryService.class);
    private final ScheduleService schedule = mock(ScheduleService.class);
    private final TaskQueryService tasks = mock(TaskQueryService.class);
    private final CommunityService community = mock(CommunityService.class);
    private final CalendarService calendar = mock(CalendarService.class);
    private final NotificationService notifications = mock(NotificationService.class);
    private final ProgressService progress = mock(ProgressService.class);
    private final AssistantService assistant = mock(AssistantService.class);
    private final DashboardFacade facade =
            new DashboardFacade(users, schedule, tasks, community, calendar, notifications, progress, assistant);

    @Test
    void should_countOnlyHighRisksAndShowFirstThreeChats_when_student() {
        givenUser(Role.STUDENT);
        when(tasks.myTasks(USER, null, false, 0, DashboardFacade.CARDS))
                .thenReturn(new PageResult<>(List.of(), 0, 3, 0));
        when(community.chats(USER)).thenReturn(chats(5));
        when(progress.month(USER, null)).thenReturn(new MonthProgress(YearMonth.of(2026, 12), 1, 4));
        when(assistant.risks(USER)).thenReturn(List.of(risk(0.9), risk(0.5), risk(0.65), risk(0.1)));

        DashboardView view = facade.dashboard(USER);

        assertThat(view.highRiskTasks())
                .as("0.9 and 0.65 are HIGH, 0.5 MEDIUM, 0.1 LOW")
                .isEqualTo(2);
        assertThat(view.chats()).extracting(ChatView::id).containsExactly(1L, 2L, 3L);
        assertThat(view.monthProgress().percent()).isEqualTo(25);
        assertThat(view.authoredTasks()).isNull();
    }

    @Test
    void should_keepAllChatsAndSkipStudentBlocks_when_teacherHasFewChats() {
        givenUser(Role.TEACHER);
        when(tasks.authoredTasks(USER, 0, DashboardFacade.CARDS)).thenReturn(new PageResult<>(List.of(), 0, 3, 0));
        when(community.chats(USER)).thenReturn(chats(2));

        DashboardView view = facade.dashboard(USER);

        assertThat(view.chats()).hasSize(2);
        assertThat(view.myTasks()).isNull();
        assertThat(view.monthProgress()).isNull();
        assertThat(view.highRiskTasks()).isNull();
        verifyNoInteractions(assistant, progress);
    }

    private void givenUser(Role role) {
        when(users.getById(USER)).thenReturn(new UserView(USER, "u@flow.edu", "Пользователь", role, null));
        when(schedule.schedule(USER, null, SchedulePeriod.DAY, null)).thenReturn(new ScheduleView(NOW, NOW, List.of()));
        when(calendar.upcoming(USER, DashboardFacade.UPCOMING_ITEMS)).thenReturn(List.of());
        when(notifications.unreadCount(USER)).thenReturn(0L);
    }

    private static List<ChatView> chats(int count) {
        return LongStream.rangeClosed(1, count)
                .mapToObj(id -> new ChatView(id, ChatKind.DIRECT, "Чат " + id, null, null, 0))
                .toList();
    }

    private static StoredRisk risk(double probability) {
        return new StoredRisk(1L, 1L, "Задача", NOW, RiskScore.of(probability, ScorerKind.RULE_BASED), NOW);
    }
}
