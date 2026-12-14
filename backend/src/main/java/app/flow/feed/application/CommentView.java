package app.flow.feed.application;

import java.time.Instant;

/** A comment with its author's name resolved. */
public record CommentView(Long id, Long postId, Long authorId, String authorName, String body, Instant createdAt) {}
