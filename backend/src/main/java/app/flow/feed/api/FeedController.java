package app.flow.feed.api;

import app.flow.feed.application.AuthorView;
import app.flow.feed.application.CommentService;
import app.flow.feed.application.CommentView;
import app.flow.feed.application.FeedService;
import app.flow.feed.domain.FeedPost;
import app.flow.feed.domain.FeedScope;
import app.flow.feed.domain.RecommendationMode;
import app.flow.shared.api.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/feed")
@Tag(name = "Feed", description = "Лента: посты, лайки, подписки")
class FeedController {

    private final FeedService service;
    private final CommentService comments;

    FeedController(FeedService service, CommentService comments) {
        this.service = service;
        this.comments = comments;
    }

    record PostRequest(@NotBlank @Size(max = 5000) String body) {}

    record PostCreatedResponse(Long id) {}

    record FeedPostResponse(
            Long id,
            Long authorId,
            String authorName,
            String body,
            Instant createdAt,
            long likes,
            long comments,
            boolean likedByMe) {
        static FeedPostResponse from(FeedPost p) {
            return new FeedPostResponse(
                    p.id(),
                    p.authorId(),
                    p.authorName(),
                    p.body(),
                    p.createdAt(),
                    p.likes(),
                    p.comments(),
                    p.likedByMe());
        }
    }

    record CommentRequest(@NotBlank @Size(max = 1000) String text) {}

    record CommentResponse(Long id, Long postId, Long authorId, String authorName, String body, Instant createdAt) {
        static CommentResponse from(CommentView c) {
            return new CommentResponse(c.id(), c.postId(), c.authorId(), c.authorName(), c.body(), c.createdAt());
        }
    }

    record AuthorResponse(Long id, String fullName, long score) {
        static AuthorResponse from(AuthorView a) {
            return new AuthorResponse(a.id(), a.fullName(), a.score());
        }
    }

    @GetMapping
    @Operation(summary = "Лента: FOLLOWING (подписки и свои) или ALL, новые сверху")
    PageResponse<FeedPostResponse> feed(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "FOLLOWING") FeedScope scope,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.feed(userId(jwt), scope, page, size), FeedPostResponse::from);
    }

    @PostMapping("/posts")
    @ResponseStatus(HttpStatus.CREATED)
    PostCreatedResponse publish(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PostRequest request) {
        return new PostCreatedResponse(service.publish(userId(jwt), request.body()));
    }

    @DeleteMapping("/posts/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deletePost", summary = "Удалить свой пост (403, если автор другой)")
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long postId) {
        service.delete(userId(jwt), postId);
    }

    @PostMapping("/posts/{postId}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Лайк (повторный ничего не меняет)")
    void like(@AuthenticationPrincipal Jwt jwt, @PathVariable Long postId) {
        service.like(userId(jwt), postId);
    }

    @DeleteMapping("/posts/{postId}/like")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unlike(@AuthenticationPrincipal Jwt jwt, @PathVariable Long postId) {
        service.unlike(userId(jwt), postId);
    }

    @GetMapping("/posts/{postId}/comments")
    @Operation(operationId = "listComments", summary = "Комментарии к посту, старые сверху (404, если поста нет)")
    PageResponse<CommentResponse> comments(
            @PathVariable Long postId,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(comments.list(postId, page, size), CommentResponse::from);
    }

    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "addComment", summary = "Прокомментировать пост (404, если поста нет)")
    CommentResponse addComment(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long postId, @Valid @RequestBody CommentRequest request) {
        return CommentResponse.from(comments.add(userId(jwt), postId, request.text()));
    }

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            operationId = "deleteComment",
            summary = "Удалить комментарий: автор комментария или автор поста (иначе 403)")
    void deleteComment(@AuthenticationPrincipal Jwt jwt, @PathVariable Long commentId) {
        comments.delete(userId(jwt), commentId);
    }

    @PostMapping("/authors/{authorId}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void follow(@AuthenticationPrincipal Jwt jwt, @PathVariable Long authorId) {
        service.follow(userId(jwt), authorId);
    }

    @DeleteMapping("/authors/{authorId}/follow")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void unfollow(@AuthenticationPrincipal Jwt jwt, @PathVariable Long authorId) {
        service.unfollow(userId(jwt), authorId);
    }

    @GetMapping("/recommendations")
    @Operation(summary = "Кого почитать: SAME_GROUP (одногруппники) или POPULAR (больше лайков за неделю)")
    List<AuthorResponse> recommendations(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "SAME_GROUP") RecommendationMode mode,
            @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit) {
        return service.recommendations(userId(jwt), mode, limit).stream()
                .map(AuthorResponse::from)
                .toList();
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
