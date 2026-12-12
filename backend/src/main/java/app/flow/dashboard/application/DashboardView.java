package app.flow.dashboard.application;

import app.flow.analytics.domain.MonthProgress;
import app.flow.calendar.domain.CalendarItem;
import app.flow.community.application.ChatView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.LessonView;
import app.flow.tasks.application.AuthoredTaskView;
import app.flow.tasks.application.StudentTaskView;
import java.util.List;
import java.util.Set;

/**
 * Everything the main screen shows, in one response. Blocks that do not apply to the role are {@code null} and
 * absent from {@code sections}.
 */
public record DashboardView(
        String fullName,
        Role role,
        Set<DashboardSection> sections,
        List<LessonView> todaySchedule,
        List<StudentTaskView> myTasks,
        List<AuthoredTaskView> authoredTasks,
        List<ChatView> chats,
        List<CalendarItem> upcoming,
        long unreadNotifications,
        MonthProgress monthProgress,
        Integer highRiskTasks) {}
