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

/** A flat (non-nested) comment under a post. Immutable; deleted by its author or the post's author. */
@Entity
@Table(name = "post_comments")
public class PostComment {

    static final int BODY_MAX_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "post_id", nullable = false, updatable = false)
    private Long postId;

    @Column(name = "author_id", nullable = false, updatable = false)
    private Long authorId;

    @Column(name = "body", nullable = false, updatable = false, length = BODY_MAX_LENGTH)
    private String body;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /** For Hibernate only. */
    protected PostComment() {}

    public PostComment(Long postId, Long authorId, String body, Instant createdAt) {
        this.postId = Objects.requireNonNull(postId, "postId must not be null");
        this.authorId = Objects.requireNonNull(authorId, "authorId must not be null");
        this.body = requireText(body, "body", BODY_MAX_LENGTH);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt must not be null");
    }

    public boolean isAuthoredBy(Long userId) {
        return authorId.equals(userId);
    }

    /** The comment author and the author of the post it sits under may delete it. */
    public boolean canBeDeletedBy(Long userId, Post post) {
        return isAuthoredBy(userId) || post.isAuthoredBy(userId);
    }

    public Long getId() {
        return id;
    }

    public Long getPostId() {
        return postId;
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
        return o instanceof PostComment other && id != null && id.equals(other.getId());
    }

    @Override
    public int hashCode() {
        return PostComment.class.hashCode();
    }

    @Override
    public String toString() {
        return "PostComment{id=" + id + ", post=" + postId + ", author=" + authorId + "}";
    }
}
