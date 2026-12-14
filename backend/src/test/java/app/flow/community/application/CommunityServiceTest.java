package app.flow.community.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.community.domain.Chat;
import app.flow.community.domain.ChatFactory;
import app.flow.community.domain.ChatMessage;
import app.flow.community.domain.ChatMessageRepository;
import app.flow.community.domain.ChatReadRepository;
import app.flow.community.domain.ChatRepository;
import app.flow.identity.application.UserQueryService;
import app.flow.learning.application.CourseQueryService;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

class CommunityServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private final ChatRepository chats = mock(ChatRepository.class);
    private final ChatMessageRepository messages = mock(ChatMessageRepository.class);
    private final ChatReadRepository reads = mock(ChatReadRepository.class);
    private final UserQueryService users = mock(UserQueryService.class);
    private final CommunityService service = new CommunityService(
            chats, messages, reads, users, mock(CourseQueryService.class), Clock.fixed(NOW, ZoneOffset.UTC));

    private final Chat direct = new ChatFactory().directChat(1L, 2L, NOW);

    @Test
    void should_markReadUpToNewestReturned_when_messagesFetched() {
        when(chats.findById(7L)).thenReturn(Optional.of(direct));
        when(messages.findLatest(7L, 50)).thenReturn(List.of(message(11L), message(14L), message(12L)));

        List<MessageView> result = service.messages(1L, 7L, null, 50);

        assertThat(result).hasSize(3);
        verify(reads).advance(7L, 1L, 14L, NOW);
    }

    @Test
    void should_notTouchMarker_when_pollReturnsNothing() {
        when(chats.findById(7L)).thenReturn(Optional.of(direct));
        when(messages.findAfter(7L, 14L, 50)).thenReturn(List.of());

        assertThat(service.messages(1L, 7L, 14L, 50)).isEmpty();

        verify(reads, never()).advance(anyLong(), anyLong(), anyLong(), any());
    }

    @Test
    void should_notTouchMarker_when_userIsNotInChat() {
        when(chats.findById(7L)).thenReturn(Optional.of(direct));

        assertThatThrownBy(() -> service.messages(99L, 7L, null, 50)).isInstanceOf(NotFoundException.class);

        verify(reads, never()).advance(anyLong(), anyLong(), anyLong(), any());
    }

    private static ChatMessage message(long id) {
        ChatMessage m = new ChatMessage(7L, 2L, "hi", NOW);
        ReflectionTestUtils.setField(m, "id", id);
        return m;
    }
}
