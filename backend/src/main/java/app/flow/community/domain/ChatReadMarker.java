package app.flow.community.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** How far a user has read a chat: the id of the last message they have seen. Only ever moves forward. */
@Entity
@Table(name = "chat_read_markers")
public class ChatReadMarker {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chat_id", nullable = false, updatable = false)
    private Long chatId;

    @Column(name = "user_id", nullable = false, updatable = false)
    private Long userId;

    @Column(name = "last_read_message_id", nullable = false)
    private long lastReadMessageId;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** For Hibernate only. */
    protected ChatReadMarker() {}

    public ChatReadMarker(Long chatId, Long userId, long lastReadMessageId, Instant now) {
        if (lastReadMessageId < 0) {
            throw new IllegalArgumentException("lastReadMessageId must not be negative");
        }
        this.chatId = Objects.requireNonNull(chatId, "chatId must not be null");
        this.userId = Objects.requireNonNull(userId, "userId must not be null");
        this.lastReadMessageId = lastReadMessageId;
        this.updatedAt = Objects.requireNonNull(now, "now must not be null");
    }

    /** Moves the marker to {@code messageId} if that is further than it is now; an older id changes nothing. */
    public void advanceTo(long messageId, Instant now) {
        if (messageId > lastReadMessageId) {
            lastReadMessageId = messageId;
            updatedAt = Objects.requireNonNull(now, "now must not be null");
        }
    }

    public Long getId() {
        return id;
    }

    public Long getChatId() {
        return chatId;
    }

    public Long getUserId() {
        return userId;
    }

    public long getLastReadMessageId() {
        return lastReadMessageId;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof ChatReadMarker other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return ChatReadMarker.class.hashCode();
    }

    @Override
    public String toString() {
        return "ChatReadMarker{chat=" + chatId + ", user=" + userId + ", lastRead=" + lastReadMessageId + "}";
    }
}
