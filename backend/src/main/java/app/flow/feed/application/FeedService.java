package app.flow.feed.application;

import app.flow.feed.domain.AuthorCandidate;
import app.flow.feed.domain.AuthorRecommendationStrategy;
import app.flow.feed.domain.FeedPost;
import app.flow.feed.domain.FeedScope;
import app.flow.feed.domain.FeedStore;
import app.flow.feed.domain.Post;
import app.flow.feed.domain.PostRepository;
import app.flow.feed.domain.RecommendationMode;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Posts, likes, follows and «кого почитать» recommendations. */
@Service
public class FeedService {

    static final int MAX_RECOMMENDATIONS = 20;

    private final PostRepository posts;
    private final FeedStore store;
    private final UserQueryService users;
    private final Clock clock;
    private final Map<RecommendationMode, AuthorRecommendationStrategy> strategies =
            new EnumMap<>(RecommendationMode.class);

    public FeedService(
            PostRepository posts,
            FeedStore store,
            UserQueryService users,
            List<AuthorRecommendationStrategy> strategies,
            Clock clock) {
        this.posts = posts;
        this.store = store;
        this.users = users;
        this.clock = clock;
        strategies.forEach(s -> this.strategies.put(s.mode(), s));
        if (this.strategies.size() != RecommendationMode.values().length) {
            throw new IllegalStateException("Every recommendation mode needs exactly one strategy");
        }
    }

    @Transactional(readOnly = true)
    public PageResult<FeedPost> feed(Long viewerId, FeedScope scope, int page, int size) {
        return new PageResult<>(store.feed(viewerId, scope, page, size), page, size, store.count(viewerId, scope));
    }

    @Transactional
    public Long publish(Long authorId, String body) {
        return posts.save(new Post(authorId, body, clock.instant())).getId();
    }

    @Transactional
    public void delete(Long userId, Long postId) {
        Post post = requirePost(postId);
        if (!post.isAuthoredBy(userId)) {
            throw new ForbiddenException("Удалить пост может только автор");
        }
        posts.delete(post);
    }

    @Transactional
    public void like(Long userId, Long postId) {
        requirePost(postId);
        store.like(postId, userId);
    }

    @Transactional
    public void unlike(Long userId, Long postId) {
        store.unlike(postId, userId);
    }

    @Transactional
    public void follow(Long followerId, Long authorId) {
        if (followerId.equals(authorId)) {
            throw new IllegalArgumentException("Нельзя подписаться на себя");
        }
        users.getById(authorId); // 404 for an unknown author
        store.follow(followerId, authorId);
    }

    @Transactional
    public void unfollow(Long followerId, Long authorId) {
        store.unfollow(followerId, authorId);
    }

    @Transactional(readOnly = true)
    public List<AuthorView> recommendations(Long userId, RecommendationMode mode, int limit) {
        if (limit < 1 || limit > MAX_RECOMMENDATIONS) {
            throw new IllegalArgumentException("limit must be between 1 and " + MAX_RECOMMENDATIONS);
        }
        UserView user = users.getById(userId);
        List<AuthorCandidate> found = strategies
                .get(mode)
                .recommend(store, userId, user.groupId(), store.followedBy(userId), clock.instant(), limit);
        Map<Long, String> names = users
                .findByIds(found.stream().map(AuthorCandidate::authorId).toList())
                .stream()
                .collect(Collectors.toMap(UserView::id, UserView::fullName));
        return found.stream()
                .map(c -> new AuthorView(c.authorId(), names.get(c.authorId()), c.score()))
                .toList();
    }

    private Post requirePost(Long postId) {
        return posts.findById(postId).orElseThrow(() -> new NotFoundException("Пост " + postId + " не найден"));
    }
}
