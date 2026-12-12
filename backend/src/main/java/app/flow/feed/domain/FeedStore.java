package app.flow.feed.domain;

import java.time.Instant;
import java.util.List;
import java.util.Set;

/** Port for the feed read model, likes and follows (plain SQL in {@code feed.infra}). */
public interface FeedStore {

    List<FeedPost> feed(Long viewerId, FeedScope scope, int page, int size);

    long count(Long viewerId, FeedScope scope);

    /** Idempotent: liking twice keeps one like. */
    void like(Long postId, Long userId);

    void unlike(Long postId, Long userId);

    /** Idempotent. */
    void follow(Long followerId, Long authorId);

    void unfollow(Long followerId, Long authorId);

    Set<Long> followedBy(Long followerId);

    /** Authors from the group who have posted, with their number of posts. */
    List<AuthorCandidate> authorsOfGroup(Long groupId);

    /** Authors with the most likes on posts published since {@code since}. */
    List<AuthorCandidate> mostLikedSince(Instant since);
}
