package app.flow.feed.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.feed.domain.Post;
import app.flow.feed.domain.PostComment;
import app.flow.feed.domain.PostCommentRepository;
import app.flow.feed.domain.PostRepository;
import app.flow.feed.domain.event.PostCommented;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.shared.domain.DomainEventPublisher;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class CommentServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long AUTHOR = 1L;
    private static final long READER = 2L;

    private final PostRepository posts = mock(PostRepository.class);
    private final PostCommentRepository comments = mock(PostCommentRepository.class);
    private final UserQueryService users = mock(UserQueryService.class);
    private final DomainEventPublisher events = mock(DomainEventPublisher.class);
    private final CommentService service =
            new CommentService(posts, comments, users, events, Clock.fixed(NOW, ZoneOffset.UTC));

    @Test
    void should_publishEventWithPostAuthor_when_commentAdded() {
        when(posts.findById(10L)).thenReturn(Optional.of(new Post(AUTHOR, "Ищу команду", NOW)));
        when(comments.save(any(PostComment.class))).thenAnswer(inv -> {
            PostComment c = inv.getArgument(0);
            ReflectionTestUtils.setField(c, "id", 33L);
            return c;
        });
        when(users.getById(READER)).thenReturn(new UserView(READER, "b@flow.kg", "Борис", Role.STUDENT, null));

        CommentView view = service.add(READER, 10L, "Я в деле");

        assertThat(view.authorName()).isEqualTo("Борис");
        ArgumentCaptor<PostCommented> event = ArgumentCaptor.forClass(PostCommented.class);
        verify(events).publish(event.capture());
        assertThat(event.getValue().postAuthorId()).isEqualTo(AUTHOR);
        assertThat(event.getValue().commenterId()).isEqualTo(READER);
        assertThat(event.getValue().commentId()).isEqualTo(33L);
        assertThat(event.getValue().body()).isEqualTo("Я в деле");
    }

    @Test
    void should_publishNothing_when_postDoesNotExist() {
        when(posts.findById(10L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.add(READER, 10L, "Я в деле")).isInstanceOf(NotFoundException.class);

        verify(events, never()).publish(any());
    }
}
