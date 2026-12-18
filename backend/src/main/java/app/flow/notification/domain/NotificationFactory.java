package app.flow.notification.domain;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Factory: one method per kind of notification, so wording and type always match and callers never assemble
 * notifications by hand. Texts are what the user sees (Russian).
 */
public class NotificationFactory {

    static final int MAX_TITLE_IN_TEXT = 120;

    public Notification newTask(Long studentId, Long taskId, String taskTitle, Instant now) {
        return new Notification(studentId, NotificationType.NEW_TASK, "Новая задача", quoted(taskTitle), taskId, now);
    }

    public Notification workSubmitted(Long authorId, Long taskId, String taskTitle, String studentName, Instant now) {
        return new Notification(
                authorId,
                NotificationType.WORK_SUBMITTED,
                "Работа сдана на проверку",
                studentName + " сдал(а) " + quoted(taskTitle),
                taskId,
                now);
    }

    public Notification workAccepted(Long studentId, Long taskId, String taskTitle, Instant now) {
        return new Notification(
                studentId, NotificationType.WORK_ACCEPTED, "Работа принята", quoted(taskTitle), taskId, now);
    }

    public Notification workReturned(Long studentId, Long taskId, String taskTitle, Instant now) {
        return new Notification(
                studentId,
                NotificationType.WORK_RETURNED,
                "Работа возвращена на доработку",
                quoted(taskTitle),
                taskId,
                now);
    }

    public Notification highRisk(Long studentId, Long taskId, String taskTitle, Instant now) {
        return new Notification(
                studentId,
                NotificationType.HIGH_RISK,
                "Высокий риск не успеть",
                quoted(taskTitle) + ": Помощник Флоу может составить план",
                taskId,
                now);
    }

    /** {@code maxScore} may be null (a task without a maximum): then only the score is shown. */
    public Notification taskGraded(
            Long studentId, Long taskId, String taskTitle, BigDecimal score, BigDecimal maxScore, Instant now) {
        String points = maxScore == null ? number(score) : number(score) + " из " + number(maxScore);
        return new Notification(
                studentId,
                NotificationType.TASK_GRADED,
                "Выставлена оценка",
                quoted(taskTitle) + ": " + points,
                taskId,
                now);
    }

    public Notification deadlineSoon(Long studentId, Long taskId, String taskTitle, Instant now) {
        return new Notification(
                studentId,
                NotificationType.DEADLINE_SOON,
                "Скоро дедлайн",
                quoted(taskTitle) + ": до срока меньше суток",
                taskId,
                now);
    }

    public Notification newMessage(Long recipientId, Long chatId, String senderName, String text, Instant now) {
        return new Notification(
                recipientId,
                NotificationType.NEW_MESSAGE,
                "Новое сообщение",
                senderName + ": " + shortened(text),
                null,
                chatId,
                null,
                now);
    }

    public Notification newComment(Long postAuthorId, Long postId, String commenterName, String text, Instant now) {
        return new Notification(
                postAuthorId,
                NotificationType.NEW_COMMENT,
                "Новый комментарий к вашему посту",
                commenterName + ": " + shortened(text),
                null,
                null,
                postId,
                now);
    }

    private static String quoted(String title) {
        return "«" + shortened(title) + "»";
    }

    private static String shortened(String text) {
        String oneLine = text.strip().replaceAll("\\s+", " ");
        return oneLine.length() > MAX_TITLE_IN_TEXT ? oneLine.substring(0, MAX_TITLE_IN_TEXT - 1) + "…" : oneLine;
    }

    // 85.00 -> "85", 87.50 -> "87,5": the way scores are written in Russian.
    private static String number(BigDecimal value) {
        return value.stripTrailingZeros().toPlainString().replace('.', ',');
    }
}
