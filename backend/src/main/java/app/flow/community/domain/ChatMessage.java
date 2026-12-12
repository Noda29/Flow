package app.flow.community.domain;

import static app.flow.shared.domain.Texts.requireText;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** A text message; immutable once sent. */
@Entity
@Table(name = "chat_messages")
public class ChatMessage {

    static final int BODY_MAX_LENGTH = 2000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "chat_id", nullable = false, updatable = false)
    private Long chatId;

    @Column(name = "author_id", nullable = false, updatable = false)
    private Long authorId;

    @Column(name = "body", nullable = false, updatable = false, length = BODY_MAX_LENGTH)
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected ChatMessage() {}

    public ChatMessage(Long chatId, Long authorId, String body, Instant createdAt) {
        this.chatId = Objects.requireNonNull(chatId, "chatId must not be null");
        this.authorId = Objects.requireNonNull(authorId, "authorId must not be null");
        this.body = requireText(body, "body", BODY_MAX_LENGTH);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public Long getId() {
        return id;
    }

    public Long getChatId() {
        return chatId;
    }

    public Long getAuthorId() {
        return authorId;
    }

    public String getBody() {
        return body;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof ChatMessage other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return ChatMessage.class.hashCode();
    }

    @Override
    public String toString() {
        return "ChatMessage{id=" + id + ", chat=" + chatId + "}";
    }
}
