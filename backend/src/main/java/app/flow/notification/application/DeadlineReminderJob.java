package app.flow.notification.application;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Hourly (by default) look for work due within the next 24 hours. Running often is harmless: the service creates at
 * most one reminder per student and task. Scheduling is switched on by {@code SchedulingConfig}
 * ({@code flow.scheduling.enabled}); tests call {@link #run()} directly.
 */
@Component
class DeadlineReminderJob {

    private final NotificationService notifications;
    private final Duration window;

    DeadlineReminderJob(
            NotificationService notifications,
            @Value("${flow.notification.deadline-reminder.window:PT24H}") Duration window) {
        this.notifications = notifications;
        this.window = window;
    }

    @Scheduled(
            initialDelayString = "${flow.notification.deadline-reminder.initial-delay:PT2M}",
            fixedDelayString = "${flow.notification.deadline-reminder.interval:PT1H}")
    public int run() {
        return notifications.remindApproachingDeadlines(window);
    }
}
