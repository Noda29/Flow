package app.flow.feed.domain;

import java.time.Instant;

/** A post as the feed shows it. */
public record FeedPost(
        Long id,
        Long authorId,
        String authorName,
        String body,
        Instant createdAt,
        long likes,
        long comments,
        boolean likedByMe) {}
