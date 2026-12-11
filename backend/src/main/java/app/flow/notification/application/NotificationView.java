package app.flow.notification.application;

import app.flow.notification.domain.Notification;
import app.flow.notification.domain.NotificationType;
import java.time.Instant;

public record NotificationView(
        Long id, NotificationType type, String title, String body, Long taskId, Instant createdAt, boolean read) {

    static NotificationView of(Notification n) {
        return new NotificationView(
                n.getId(), n.getType(), n.getTitle(), n.getBody(), n.getTaskId(), n.getCreatedAt(), n.isRead());
    }
}
