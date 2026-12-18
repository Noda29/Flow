package app.flow.community.domain;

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
import java.util.Optional;

/** A chat; created only by {@link ChatFactory}, which keeps the shape of each kind valid. Immutable afterwards. */
@Entity
@Table(name = "chats")
public class Chat {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false, updatable = false, length = 10)
    private ChatKind kind;

    @Column(name = "study_group_id", updatable = false)
    private Long studyGroupId;

    @Column(name = "user_low", updatable = false)
    private Long userLow;

    @Column(name = "user_high", updatable = false)
    private Long userHigh;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected Chat() {}

    Chat(ChatKind kind, Long studyGroupId, Long userLow, Long userHigh, Instant createdAt) {
        this.kind = Objects.requireNonNull(kind, "kind must not be null");
        this.studyGroupId = studyGroupId;
        this.userLow = userLow;
        this.userHigh = userHigh;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    /** For a direct chat: is the user one of the two? (Group membership is decided outside, from the group.) */
    public boolean isParticipant(Long userId) {
        return kind == ChatKind.DIRECT && (userId.equals(userLow) || userId.equals(userHigh));
    }

    /** For a direct chat: the participant who is not {@code userId}. */
    public Long otherParticipant(Long userId) {
        if (!isParticipant(userId)) {
            throw new IllegalArgumentException("user " + userId + " is not in this direct chat");
        }
        return userId.equals(userLow) ? userHigh : userLow;
    }

    /**
     * Who should hear about a message {@code senderId} sent here: the other participant of a direct chat. A group
     * chat has no single recipient (its members see the unread counter instead), so the answer is empty.
     */
    public Optional<Long> recipientOfMessageFrom(Long senderId) {
        return isParticipant(senderId) ? Optional.of(otherParticipant(senderId)) : Optional.empty();
    }

    public Long getId() {
        return id;
    }

    public ChatKind getKind() {
        return kind;
    }

    public Long getStudyGroupId() {
        return studyGroupId;
    }

    public Long getUserLow() {
        return userLow;
    }

    public Long getUserHigh() {
        return userHigh;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Chat other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Chat.class.hashCode();
    }

    @Override
    public String toString() {
        return "Chat{id=" + id + ", kind=" + kind + "}";
    }
}
