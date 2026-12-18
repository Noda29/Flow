package app.flow.notification.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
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

    @Test
    void should_writeScoreAsInRussian_when_gradeNotified() {
        Notification graded = factory.taskGraded(7L, 1L, "Эссе", new BigDecimal("87.50"), new BigDecimal("100"), NOW);
        Notification noMax = factory.taskGraded(7L, 1L, "Эссе", new BigDecimal("5.00"), null, NOW);

        assertThat(graded.getType()).isEqualTo(NotificationType.TASK_GRADED);
        assertThat(graded.getBody()).isEqualTo("«Эссе»: 87,5 из 100");
        assertThat(noMax.getBody()).isEqualTo("«Эссе»: 5");
        assertThat(graded.getTaskId()).isEqualTo(1L);
    }

    @Test
    void should_pointAtTaskChatOrPost_when_builtForNewTypes() {
        Notification soon = factory.deadlineSoon(7L, 1L, "Эссе", NOW);
        Notification message = factory.newMessage(7L, 5L, "Борис", "  Привет,\n как дела?  ", NOW);
        Notification comment = factory.newComment(7L, 9L, "Борис", "Круто!", NOW);

        assertThat(soon.getType()).isEqualTo(NotificationType.DEADLINE_SOON);
        assertThat(soon.getBody()).isEqualTo("«Эссе»: до срока меньше суток");
        assertThat(message.getChatId()).isEqualTo(5L);
        assertThat(message.getBody()).isEqualTo("Борис: Привет, как дела?");
        assertThat(message.getTaskId()).isNull();
        assertThat(comment.getPostId()).isEqualTo(9L);
        assertThat(comment.getChatId()).isNull();
    }

    @Test
    void should_rejectInconsistentReferences_when_sameRulesAsTableChecks() {
        assertThatThrownBy(() -> new Notification(7L, NotificationType.DEADLINE_SOON, "x", null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Notification(7L, NotificationType.NEW_MESSAGE, "x", null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Notification(7L, NotificationType.NEW_TASK, "x", null, 1L, 5L, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Notification(7L, NotificationType.NEW_COMMENT, "x", null, null, null, null, NOW))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
