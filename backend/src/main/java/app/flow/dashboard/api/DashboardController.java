package app.flow.dashboard.api;

import app.flow.analytics.domain.MonthProgress;
import app.flow.calendar.domain.CalendarItem;
import app.flow.community.application.ChatView;
import app.flow.dashboard.application.DashboardFacade;
import app.flow.dashboard.application.DashboardSection;
import app.flow.dashboard.application.DashboardView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.LessonView;
import app.flow.tasks.application.AuthoredTaskView;
import app.flow.tasks.application.StudentTaskView;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** «Главная» in one request. Blocks that do not apply to the role are {@code null} and absent from sections. */
@RestController
@RequestMapping("/api/dashboard")
@Tag(name = "Dashboard", description = "Главный экран")
class DashboardController {

    private final DashboardFacade facade;

    DashboardController(DashboardFacade facade) {
        this.facade = facade;
    }

    record LessonCard(Instant startsAt, Instant endsAt, String subjectName, String type, String roomCode) {
        static LessonCard from(LessonView l) {
            return new LessonCard(
                    l.startsAt(), l.endsAt(), l.subjectName(), l.type().name(), l.roomCode());
        }
    }

    record TaskCard(Long taskId, String title, String subjectName, Instant deadline, String status, String author) {
        static TaskCard from(StudentTaskView t) {
            return new TaskCard(
                    t.taskId(),
                    t.title(),
                    t.subjectName(),
                    t.deadline(),
                    t.status().name(),
                    t.author().fullName());
        }
    }

    record AuthoredTaskCard(Long taskId, String title, String subjectName, Instant deadline, int assigned, int done) {
        static AuthoredTaskCard from(AuthoredTaskView t) {
            return new AuthoredTaskCard(t.taskId(), t.title(), t.subjectName(), t.deadline(), t.assigned(), t.done());
        }
    }

    record ChatCard(Long chatId, String title, String lastMessage, Instant lastMessageAt) {
        static ChatCard from(ChatView c) {
            return new ChatCard(c.id(), c.title(), c.lastMessage(), c.lastMessageAt());
        }
    }

    record EventCard(String itemType, String title, String subtype, Instant startsAt) {
        static EventCard from(CalendarItem i) {
            return new EventCard(i.itemType(), i.title(), i.subtype(), i.startsAt());
        }
    }

    record ProgressCard(String month, int done, int total, int percent) {
        static ProgressCard from(MonthProgress p) {
            return new ProgressCard(p.month().toString(), p.done(), p.total(), p.percent());
        }
    }

    record DashboardResponse(
            String fullName,
            Role role,
            Set<DashboardSection> sections,
            List<LessonCard> todaySchedule,
            List<TaskCard> myTasks,
            List<AuthoredTaskCard> authoredTasks,
            List<ChatCard> chats,
            List<EventCard> upcoming,
            long unreadNotifications,
            ProgressCard monthProgress,
            Integer highRiskTasks) {

        static DashboardResponse from(DashboardView v) {
            return new DashboardResponse(
                    v.fullName(),
                    v.role(),
                    v.sections(),
                    map(v.todaySchedule(), LessonCard::from),
                    map(v.myTasks(), TaskCard::from),
                    map(v.authoredTasks(), AuthoredTaskCard::from),
                    map(v.chats(), ChatCard::from),
                    map(v.upcoming(), EventCard::from),
                    v.unreadNotifications(),
                    v.monthProgress() == null ? null : ProgressCard.from(v.monthProgress()),
                    v.highRiskTasks());
        }

        private static <A, B> List<B> map(List<A> items, Function<A, B> mapper) {
            return items == null ? null : items.stream().map(mapper).toList();
        }
    }

    @GetMapping
    @Operation(summary = "Главная: расписание на сегодня, задачи, чаты, события, уведомления, прогресс, риски")
    DashboardResponse dashboard(@AuthenticationPrincipal Jwt jwt) {
        return DashboardResponse.from(facade.dashboard(Long.valueOf(jwt.getSubject())));
    }
}
