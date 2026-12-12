package app.flow.feed.domain;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Set;

/**
 * Strategy: whom to suggest following. Template Method: the common rules (never yourself, never somebody you already
 * follow, best first, at most {@code limit}) live here; a strategy only says where candidates come from.
 */
public abstract class AuthorRecommendationStrategy {

    public abstract RecommendationMode mode();

    /** Raw candidates with scores; filtering and ranking are done by {@link #recommend}. */
    protected abstract List<AuthorCandidate> candidates(FeedStore store, Long groupId, Instant now);

    public final List<AuthorCandidate> recommend(
            FeedStore store, Long userId, Long groupId, Set<Long> alreadyFollowed, Instant now, int limit) {
        return candidates(store, groupId, now).stream()
                .filter(c -> !c.authorId().equals(userId))
                .filter(c -> !alreadyFollowed.contains(c.authorId()))
                .sorted(Comparator.comparingLong(AuthorCandidate::score)
                        .reversed()
                        .thenComparing(AuthorCandidate::authorId))
                .limit(limit)
                .toList();
    }
}
