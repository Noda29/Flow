package app.flow.notes.domain;

import static app.flow.shared.domain.Texts.optionalText;
import static app.flow.shared.domain.Texts.requireText;

import jakarta.persistence.CollectionTable;
import jakarta.persistence.Column;
import jakarta.persistence.ElementCollection;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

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

    @Column(name = "pinned", nullable = false)
    private boolean pinned;

    @ElementCollection
    @CollectionTable(name = "note_tags", joinColumns = @JoinColumn(name = "note_id"))
    @Column(name = "tag", nullable = false, length = NoteTags.TAG_MAX_LENGTH)
    private Set<String> tags = new LinkedHashSet<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected Note() {}

    public Note(
            Long ownerId,
            String title,
            String content,
            Long courseOfferingId,
            boolean pinned,
            Collection<String> tags,
            Instant createdAt) {
        this.ownerId = Objects.requireNonNull(ownerId, "ownerId must not be null");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
        edit(title, content, courseOfferingId, pinned, tags);
    }

    /** Replaces title, content, course, pin and tags together; nothing changes if any is invalid. */
    public void edit(
            String newTitle,
            String newContent,
            Long newCourseOfferingId,
            boolean newPinned,
            Collection<String> newTags) {
        String checkedTitle = requireText(newTitle, "title", TITLE_MAX_LENGTH);
        String checkedContent = optionalText(newContent, "content", CONTENT_MAX_LENGTH);
        this.title = checkedTitle;
        this.content = checkedContent;
        Set<String> checkedTags = NoteTags.normalize(newTags);
        this.courseOfferingId = newCourseOfferingId;
        this.pinned = newPinned;
        this.tags.clear();
        this.tags.addAll(checkedTags);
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

    public boolean isPinned() {
        return pinned;
    }

    /** Normalized tags, in the order given; read-only view. */
    public Set<String> getTags() {
        return Collections.unmodifiableSet(tags);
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
