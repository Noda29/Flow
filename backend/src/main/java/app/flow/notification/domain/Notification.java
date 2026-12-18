package app.flow.notification.domain;

import static app.flow.shared.domain.Texts.optionalText;
import static app.flow.shared.domain.Texts.requireText;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** A message for one user. Created by {@link NotificationFactory}; the only change afterwards is reading it. */
@Entity
@Table(name = "notifications")
public class Notification {

    static final int TITLE_MAX_LENGTH = 200;
    static final int BODY_MAX_LENGTH = 500;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_id", nullable = false, updatable = false)
    private Long recipientId;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, updatable = false, length = 30)
    private NotificationType type;

    @Column(name = "title", nullable = false, updatable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Column(name = "body", updatable = false, length = BODY_MAX_LENGTH)
    private String body;

    @Column(name = "task_id", updatable = false)
    private Long taskId;

    @Column(name = "chat_id", updatable = false)
    private Long chatId;

    @Column(name = "post_id", updatable = false)
    private Long postId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "read_at")
    private Instant readAt;

    /** For Hibernate only. */
    protected Notification() {}

    public Notification(
            Long recipientId, NotificationType type, String title, String body, Long taskId, Instant createdAt) {
        this(recipientId, type, title, body, taskId, null, null, createdAt);
    }

    /**
     * Full form, used by {@link NotificationFactory}. Same rules as the CHECKs of the table: a chat only for
     * {@code NEW_MESSAGE}, a post only for {@code NEW_COMMENT}, a task for the types that are about a task.
     */
    Notification(
            Long recipientId,
            NotificationType type,
            String title,
            String body,
            Long taskId,
            Long chatId,
            Long postId,
            Instant createdAt) {
        this.recipientId = Objects.requireNonNull(recipientId, "recipientId must not be null");
        this.type = Objects.requireNonNull(type, "type must not be null");
        this.title = requireText(title, "title", TITLE_MAX_LENGTH);
        this.body = optionalText(body, "body", BODY_MAX_LENGTH);
        if (type.requiresTask() && taskId == null) {
            throw new IllegalArgumentException(type + " must refer to a task");
        }
        if ((type == NotificationType.NEW_MESSAGE) != (chatId != null)) {
            throw new IllegalArgumentException("only NEW_MESSAGE refers to a chat, and it always does");
        }
        if ((type == NotificationType.NEW_COMMENT) != (postId != null)) {
            throw new IllegalArgumentException("only NEW_COMMENT refers to a post, and it always does");
        }
        this.taskId = taskId;
        this.chatId = chatId;
        this.postId = postId;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    /** Idempotent: reading twice keeps the first time. */
    public void markRead(Instant now) {
        if (readAt == null) {
            readAt = now.isBefore(createdAt) ? createdAt : now;
        }
    }

    public boolean isRead() {
        return readAt != null;
    }

    public boolean isFor(Long userId) {
        return recipientId.equals(userId);
    }

    public Long getId() {
        return id;
    }

    public Long getRecipientId() {
        return recipientId;
    }

    public NotificationType getType() {
        return type;
    }

    public String getTitle() {
        return title;
    }

    public String getBody() {
        return body;
    }

    public Long getTaskId() {
        return taskId;
    }

    public Long getChatId() {
        return chatId;
    }

    public Long getPostId() {
        return postId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getReadAt() {
        return readAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Notification other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Notification.class.hashCode();
    }

    @Override
    public String toString() {
        return "Notification{id=" + id + ", type=" + type + ", recipient=" + recipientId + "}";
    }
}
