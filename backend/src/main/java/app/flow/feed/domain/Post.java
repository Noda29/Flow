package app.flow.feed.domain;

import static app.flow.shared.domain.Texts.requireText;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.Objects;

/** A text post. Immutable once published (Lite: no editing); the author may delete it. */
@Entity
@Table(name = "posts")
public class Post {

    static final int BODY_MAX_LENGTH = 5000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "author_id", nullable = false, updatable = false)
    private Long authorId;

    @Column(name = "body", nullable = false, updatable = false, length = BODY_MAX_LENGTH)
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected Post() {}

    public Post(Long authorId, String body, Instant createdAt) {
        this.authorId = Objects.requireNonNull(authorId, "authorId must not be null");
        this.body = requireText(body, "body", BODY_MAX_LENGTH);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public boolean isAuthoredBy(Long userId) {
        return authorId.equals(userId);
    }

    public Long getId() {
        return id;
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
        return o instanceof Post other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return Post.class.hashCode();
    }

    @Override
    public String toString() {
        return "Post{id=" + id + ", author=" + authorId + "}";
    }
}
