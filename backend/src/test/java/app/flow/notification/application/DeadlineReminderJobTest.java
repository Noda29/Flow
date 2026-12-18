package app.flow.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Duration;
import org.junit.jupiter.api.Test;

class DeadlineReminderJobTest {

    private final NotificationService notifications = mock(NotificationService.class);

    @Test
    void should_remindWithConfiguredWindow_when_run() {
        when(notifications.remindApproachingDeadlines(Duration.ofHours(24))).thenReturn(3);
        DeadlineReminderJob job = new DeadlineReminderJob(notifications, Duration.ofHours(24));

        assertThat(job.run()).isEqualTo(3);

        verify(notifications).remindApproachingDeadlines(Duration.ofHours(24));
    }
}
