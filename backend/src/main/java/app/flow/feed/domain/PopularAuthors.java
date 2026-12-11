package app.flow.feed.domain;

import java.time.Duration;
import java.time.Instant;
import java.util.List;

/** Authors whose posts collected the most likes during the last week. */
public class PopularAuthors extends AuthorRecommendationStrategy {

    static final Duration WINDOW = Duration.ofDays(7);

    @Override
    public RecommendationMode mode() {
        return RecommendationMode.POPULAR;
    }

    @Override
    protected List<AuthorCandidate> candidates(FeedStore store, Long groupId, Instant now) {
        return store.mostLikedSince(now.minus(WINDOW));
    }
}
