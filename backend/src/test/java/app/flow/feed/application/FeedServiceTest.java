package app.flow.feed.application;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import app.flow.feed.domain.AuthorRecommendationStrategy;
import app.flow.feed.domain.FeedStore;
import app.flow.feed.domain.PopularAuthors;
import app.flow.feed.domain.Post;
import app.flow.feed.domain.PostRepository;
import app.flow.feed.domain.RecommendationMode;
import app.flow.feed.domain.SameGroupAuthors;
import app.flow.identity.application.UserQueryService;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class FeedServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long AUTHOR = 5L;
    private static final long OTHER = 6L;

    private final PostRepository posts = mock(PostRepository.class);
    private final FeedStore store = mock(FeedStore.class);
    private final UserQueryService users = mock(UserQueryService.class);
    private final FeedService service = new FeedService(
            posts,
            store,
            users,
            List.of(new SameGroupAuthors(), new PopularAuthors()),
            Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void should_deletePost_when_authorDeletesIt() {
        Post post = new Post(AUTHOR, "Ищу команду на хакатон", NOW);
        when(posts.findById(1L)).thenReturn(Optional.of(post));

        service.delete(AUTHOR, 1L);

        verify(posts).delete(post);
    }

    @Test
    void should_forbidAndKeepPost_when_someoneElseDeletesIt() {
        when(posts.findById(1L)).thenReturn(Optional.of(new Post(AUTHOR, "Ищу команду на хакатон", NOW)));

        assertThatThrownBy(() -> service.delete(OTHER, 1L)).isInstanceOf(ForbiddenException.class);
        verify(posts, never()).delete(any());
    }

    @Test
    void should_throwNotFoundAndStoreNoLike_when_postMissing() {
        when(posts.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.like(OTHER, 9L)).isInstanceOf(NotFoundException.class);
        verify(store, never()).like(anyLong(), anyLong());
    }

    @Test
    void should_reject_when_followingYourself() {
        assertThatThrownBy(() -> service.follow(AUTHOR, AUTHOR)).isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(users);
        verify(store, never()).follow(anyLong(), anyLong());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, -1, FeedService.MAX_RECOMMENDATIONS + 1})
    void should_rejectBeforeAnyQuery_when_recommendationLimitOutOfRange(int limit) {
        assertThatThrownBy(() -> service.recommendations(AUTHOR, RecommendationMode.POPULAR, limit))
                .isInstanceOf(IllegalArgumentException.class);
        verifyNoInteractions(users, store);
    }

    @Test
    void should_failAtStartup_when_aRecommendationModeHasNoStrategy() {
        Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
        List<AuthorRecommendationStrategy> onlyPopular = List.of(new PopularAuthors());

        assertThatThrownBy(() -> new FeedService(posts, store, users, onlyPopular, clock))
                .isInstanceOf(IllegalStateException.class);
        assertThatCode(() -> new FeedService(
                        posts, store, users, List.of(new PopularAuthors(), new SameGroupAuthors()), clock))
                .doesNotThrowAnyException();
    }
}
