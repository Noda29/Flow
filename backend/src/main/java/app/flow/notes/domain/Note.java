package app.flow.notes.domain;

import static app.flow.shared.domain.Texts.optionalText;
import static app.flow.shared.domain.Texts.requireText;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** A personal note, optionally about a course. Not mapped: {@code updated_at} (trigger). */
@Entity
@Table(name = "notes")
public class Note {

    static final int TITLE_MAX_LENGTH = 200;
    static final int CONTENT_MAX_LENGTH = 20_000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "owner_id", nullable = false, updatable = false)
    private Long ownerId;

    @Column(name = "title", nullable = false, length = TITLE_MAX_LENGTH)
    private String title;

    @Column(name = "content", length = CONTENT_MAX_LENGTH)
    private String content;

    @Column(name = "course_offering_id")
    private Long courseOfferingId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected Note() {}

    public Note(Long ownerId, String title, String content, Long courseOfferingId, Instant createdAt) {
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        edit(title, content, courseOfferingId);
    }

    /** Replaces title, content and course together; nothing changes if any is invalid. */
    public void edit(String newTitle, String newContent, Long newCourseOfferingId) {
        String checkedTitle = requireText(newTitle, "title", TITLE_MAX_LENGTH);
        String checkedContent = optionalText(newContent, "content", CONTENT_MAX_LENGTH);
        this.title = checkedTitle;
        this.content = checkedContent;
        this.courseOfferingId = newCourseOfferingId;
    }

    public boolean isOwnedBy(Long userId) {
        return ownerId.equals(userId);
    }

    public Long getId() {
        return id;
    }

    public Long getOwnerId() {
        return ownerId;
    }

    public String getTitle() {
        return title;
    }

    public String getContent() {
        return content;
    }

    public Long getCourseOfferingId() {
        return courseOfferingId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        return o instanceof Note other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Note.class.hashCode();
    }

    @Override
    public String toString() {
        return "Note{id=" + id + ", owner=" + ownerId + "}";
    }
}
