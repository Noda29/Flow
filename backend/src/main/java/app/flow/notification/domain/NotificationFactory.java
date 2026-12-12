package app.flow.notification.domain;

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

    private static String quoted(String title) {
        String shortTitle =
                title.length() > MAX_TITLE_IN_TEXT ? title.substring(0, MAX_TITLE_IN_TEXT - 1) + "…" : title;
        return "«" + shortTitle + "»";
    }
}
