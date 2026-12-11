package app.flow.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class NotificationTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private final NotificationFactory factory = new NotificationFactory();

    @Test
    void should_keepFirstReadTime_when_readTwice() {
        Notification n = factory.newTask(7L, 1L, "Эссе", NOW);

        n.markRead(NOW.plusSeconds(60));
        n.markRead(NOW.plusSeconds(120));

        assertThat(n.isRead()).isTrue();
        assertThat(n.getReadAt()).isEqualTo(NOW.plusSeconds(60));
    }

    @Test
    void should_neverBeReadBeforeCreated_when_clockIsBehind() {
        Notification n = factory.newTask(7L, 1L, "Эссе", NOW);

        n.markRead(NOW.minusSeconds(5));

        assertThat(n.getReadAt()).isEqualTo(NOW);
    }

    @Test
    void should_buildEveryTypeWithTaskTitle_when_usingFactory() {
        assertThat(factory.newTask(7L, 1L, "Эссе", NOW).getType()).isEqualTo(NotificationType.NEW_TASK);
        Notification submitted = factory.workSubmitted(3L, 1L, "Эссе", "Анна", NOW);
        assertThat(submitted.getRecipientId()).isEqualTo(3L);
        assertThat(submitted.getBody()).isEqualTo("Анна сдал(а) «Эссе»");
        assertThat(factory.workAccepted(7L, 1L, "Эссе", NOW).getType()).isEqualTo(NotificationType.WORK_ACCEPTED);
        assertThat(factory.workReturned(7L, 1L, "Эссе", NOW).getType()).isEqualTo(NotificationType.WORK_RETURNED);
        assertThat(factory.highRisk(7L, 1L, "Эссе", NOW).getBody()).startsWith("«Эссе»");
    }

    @Test
    void should_shortenLongTitle_when_quoting() {
        String body = factory.newTask(7L, 1L, "x".repeat(300), NOW).getBody();

        assertThat(body).hasSize(NotificationFactory.MAX_TITLE_IN_TEXT + 2).endsWith("…»");
    }

    @Test
    void should_reject_when_recipientMissing() {
        assertThatThrownBy(() -> factory.newTask(null, 1L, "Эссе", NOW)).isInstanceOf(NullPointerException.class);
    }
}
