package app.flow.calendar.domain;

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

/** A calendar event («Встреча с куратором», «Субботник»). Not mapped: {@code updated_at} (trigger). */
@Entity
@Table(name = "calendar_events")
public class CalendarEvent {

    static final int TITLE_MAX_LENGTH = 200;
    static final int DESCRIPTION_MAX_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "scope", nullable = false, updatable = false, length = 10)
    private EventScope scope;

    @Column(name = "title", nullable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Column(name = "description", length = DESCRIPTION_MAX_LENGTH)
    private String description;

    @Column(name = "starts_at", nullable = false)
    private Instant startsAt;

    @Column(name = "ends_at", nullable = false)
    private Instant endsAt;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(name = "group_id", updatable = false)
    private Long groupId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected CalendarEvent() {}

    /** {@code groupId} is required for GROUP events and must be {@code null} otherwise. */
    public CalendarEvent(
            EventScope scope,
            String title,
            String description,
            Instant startsAt,
            Instant endsAt,
            Long ownerId,
            Long groupId,
            Instant createdAt) {
        this.scope = Objects.requireNonNull(scope, "scope must not be null");
        if ((scope == EventScope.GROUP) != (groupId != null)) {
            throw new IllegalArgumentException("groupId is required for GROUP events and not allowed otherwise");
        }
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId must not be null");
        this.groupId = groupId;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        edit(title, description, startsAt, endsAt);
    }

    /** Replaces the editable fields together; nothing changes if any of them is invalid. */
    public void edit(String newTitle, String newDescription, Instant newStartsAt, Instant newEndsAt) {
        String checkedTitle = requireText(newTitle, "title", TITLE_MAX_LENGTH);
        String checkedDescription = optionalText(newDescription, "description", DESCRIPTION_MAX_LENGTH);
        Objects.requireNonNull(newStartsAt, "startsAt must not be null");
        Objects.requireNonNull(newEndsAt, "endsAt must not be null");
        if (newEndsAt.isBefore(newStartsAt)) {
            throw new IllegalArgumentException("endsAt must not be before startsAt");
        }
        this.title = checkedTitle;
        this.description = checkedDescription;
        this.startsAt = newStartsAt;
        this.endsAt = newEndsAt;
    }

    public boolean isOwnedBy(Long userId) {
        return ownerId.equals(userId);
    }

    public Long getId() {
        return id;
    }

    public EventScope getScope() {
        return scope;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public Instant getStartsAt() {
        return startsAt;
    }

    public Instant getEndsAt() {
        return endsAt;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public Long getGroupId() {
        return groupId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof CalendarEvent other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return CalendarEvent.class.hashCode();
    }

    @Override
    public String toString() {
        return "CalendarEvent{id=" + id + ", scope=" + scope + ", startsAt=" + startsAt + "}";
    }
}
