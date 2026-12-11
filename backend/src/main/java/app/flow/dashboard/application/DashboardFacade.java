package app.flow.dashboard.application;

import static app.flow.dashboard.application.DashboardSection.AUTHORED_TASKS;
import static app.flow.dashboard.application.DashboardSection.CHATS;
import static app.flow.dashboard.application.DashboardSection.MY_TASKS;
import static app.flow.dashboard.application.DashboardSection.PROGRESS;
import static app.flow.dashboard.application.DashboardSection.RISKS;
import static app.flow.dashboard.application.DashboardSection.SCHEDULE;
import static app.flow.dashboard.application.DashboardSection.UPCOMING;

import app.flow.analytics.application.ProgressService;
import app.flow.assistant.application.AssistantService;
import app.flow.assistant.domain.RiskLevel;
import app.flow.calendar.application.CalendarService;
import app.flow.community.application.CommunityService;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.schedule.ScheduleService;
import app.flow.learning.domain.SchedulePeriod;
import app.flow.notification.application.NotificationService;
import app.flow.tasks.application.TaskQueryService;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;

/**
 * Facade: the main screen in one call. It owns no data and no rules; it asks the public services of the other
 * modules for a few items each. Which blocks a role sees is the table below, not a chain of ifs.
 */
@Service
public class DashboardFacade {

    static final int CARDS = 3;
    static final int UPCOMING_ITEMS = 4;

    private static final Map<Role, Set<DashboardSection>> SECTIONS = new EnumMap<>(Map.of(
            Role.STUDENT, EnumSet.of(SCHEDULE, MY_TASKS, CHATS, UPCOMING, PROGRESS, RISKS),
            Role.TEACHER, EnumSet.of(SCHEDULE, AUTHORED_TASKS, CHATS, UPCOMING),
            Role.CURATOR, EnumSet.of(SCHEDULE, CHATS, UPCOMING),
            // An administrator has no own timetable (the schedule needs a group) and no chats.
            Role.ADMIN, EnumSet.of(UPCOMING)));

    private final UserQueryService users;
    private final ScheduleService schedule;
    private final TaskQueryService tasks;
    private final CommunityService community;
    private final CalendarService calendar;
    private final NotificationService notifications;
    private final ProgressService progress;
    private final AssistantService assistant;

    public DashboardFacade(
            UserQueryService users,
            ScheduleService schedule,
            TaskQueryService tasks,
            CommunityService community,
            CalendarService calendar,
            NotificationService notifications,
            ProgressService progress,
            AssistantService assistant) {
        this.users = users;
        this.schedule = schedule;
        this.tasks = tasks;
        this.community = community;
        this.calendar = calendar;
        this.notifications = notifications;
        this.progress = progress;
        this.assistant = assistant;
    }

    public DashboardView dashboard(Long userId) {
        UserView user = users.getById(userId);
        Set<DashboardSection> sections = SECTIONS.get(user.role());
        return new DashboardView(
                user.fullName(),
                user.role(),
                sections,
                sections.contains(SCHEDULE)
                        ? schedule.schedule(userId, null, SchedulePeriod.DAY, null)
                                .lessons()
                        : null,
                sections.contains(MY_TASKS)
                        ? tasks.myTasks(userId, null, false, 0, CARDS).items()
                        : null,
                sections.contains(AUTHORED_TASKS)
                        ? tasks.authoredTasks(userId, 0, CARDS).items()
                        : null,
                sections.contains(CHATS) ? first(community.chats(userId)) : null,
                sections.contains(UPCOMING) ? calendar.upcoming(userId, UPCOMING_ITEMS) : null,
                notifications.unreadCount(userId),
                sections.contains(PROGRESS) ? progress.month(userId, null) : null,
                sections.contains(RISKS)
                        ? (int) assistant.risks(userId).stream()
                                .filter(r -> r.score().level() == RiskLevel.HIGH)
                                .count()
                        : null);
    }

    private static <T> List<T> first(List<T> items) {
        return items.size() <= CARDS ? items : items.subList(0, CARDS);
    }
}
