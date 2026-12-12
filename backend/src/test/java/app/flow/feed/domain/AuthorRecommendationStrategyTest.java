package app.flow.feed.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AuthorRecommendationStrategyTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long ME = 1L;

    private final FeedStore store = mock(FeedStore.class);

    @Test
    void should_skipMeAndFollowedAndRankByScore_when_recommendingClassmates() {
        when(store.authorsOfGroup(11L))
                .thenReturn(List.of(
                        new AuthorCandidate(ME, 50),
                        new AuthorCandidate(2L, 3),
                        new AuthorCandidate(3L, 9),
                        new AuthorCandidate(4L, 7),
                        new AuthorCandidate(5L, 1)));

        List<AuthorCandidate> found = new SameGroupAuthors().recommend(store, ME, 11L, Set.of(4L), NOW, 2);

        assertThat(found).extracting(AuthorCandidate::authorId).containsExactly(3L, 2L);
    }

    @Test
    void should_suggestNobody_when_userHasNoGroup() {
        assertThat(new SameGroupAuthors().recommend(store, ME, null, Set.of(), NOW, 5))
                .isEmpty();
        verify(store, never()).authorsOfGroup(any());
    }

    @Test
    void should_lookAtLastWeek_when_recommendingPopularAuthors() {
        when(store.mostLikedSince(NOW.minus(PopularAuthors.WINDOW)))
                .thenReturn(List.of(new AuthorCandidate(2L, 4), new AuthorCandidate(3L, 4)));

        List<AuthorCandidate> found = new PopularAuthors().recommend(store, ME, 11L, Set.of(), NOW, 5);

        assertThat(found).extracting(AuthorCandidate::authorId).containsExactly(2L, 3L); // ties by id
    }
}
