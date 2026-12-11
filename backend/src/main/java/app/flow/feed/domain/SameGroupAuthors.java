package app.flow.feed.domain;

import java.time.Instant;
import java.util.List;

/** Classmates who write, the most active first. Without a group (staff) there is nobody to suggest. */
public class SameGroupAuthors extends AuthorRecommendationStrategy {

    @Override
    public RecommendationMode mode() {
        return RecommendationMode.SAME_GROUP;
    }

    @Override
    protected List<AuthorCandidate> candidates(FeedStore store, Long groupId, Instant now) {
        return groupId == null ? List.of() : store.authorsOfGroup(groupId);
    }
}
