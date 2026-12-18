package app.flow.feed.application;

import app.flow.feed.domain.Post;
import app.flow.feed.domain.PostComment;
import app.flow.feed.domain.PostCommentRepository;
import app.flow.feed.domain.PostRepository;
import app.flow.feed.domain.event.PostCommented;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.shared.application.PageResult;
import app.flow.shared.domain.DomainEventPublisher;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Flat comments under feed posts. A new comment publishes {@link PostCommented} (the post's author is notified). */
@Service
public class CommentService {

    private final PostRepository posts;
    private final PostCommentRepository comments;
    private final UserQueryService users;
    private final DomainEventPublisher events;
    private final Clock clock;

    public CommentService(
            PostRepository posts,
            PostCommentRepository comments,
            UserQueryService users,
            DomainEventPublisher events,
            Clock clock) {
        this.posts = posts;
        this.comments = comments;
        this.users = users;
        this.events = events;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public PageResult<CommentView> list(Long postId, int page, int size) {
        requirePost(postId);
        List<PostComment> found = comments.findPage(postId, page, size);
        Map<Long, String> names =
                users
                        .findByIds(found.stream()
                                .map(PostComment::getAuthorId)
                                .distinct()
                                .toList())
                        .stream()
                        .collect(Collectors.toMap(UserView::id, UserView::fullName));
        List<CommentView> items =
                found.stream().map(c -> view(c, names.get(c.getAuthorId()))).toList();
        return new PageResult<>(items, page, size, comments.countByPostId(postId));
    }

    @Transactional
    public CommentView add(Long userId, Long postId, String text) {
        Post post = requirePost(postId);
        PostComment saved = comments.save(new PostComment(postId, userId, text, clock.instant()));
        events.publish(new PostCommented(
                postId, saved.getId(), post.getAuthorId(), userId, saved.getBody(), saved.getCreatedAt()));
        return view(saved, users.getById(userId).fullName());
    }

    @Transactional
    public void delete(Long userId, Long commentId) {
        PostComment comment =
                comments.findById(commentId).orElseThrow(() -> new NotFoundException("Комментарий не найден"));
        Post post = requirePost(comment.getPostId());
        if (!comment.canBeDeletedBy(userId, post)) {
            throw new ForbiddenException("Удалить комментарий может его автор или автор поста");
        }
        comments.delete(comment);
    }

    private Post requirePost(Long postId) {
        return posts.findById(postId).orElseThrow(() -> new NotFoundException("Пост " + postId + " не найден"));
    }

    private static CommentView view(PostComment c, String authorName) {
        return new CommentView(c.getId(), c.getPostId(), c.getAuthorId(), authorName, c.getBody(), c.getCreatedAt());
    }
}
