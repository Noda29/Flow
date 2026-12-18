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
import app.flow.community.domain.event.DirectMessageSent;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.learning.application.CourseQueryService;
import app.flow.shared.domain.DomainEventPublisher;
import app.flow.shared.error.NotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;

class CommunityServiceTest {

    private static final Instant NOW = Instant.parse("2026-01-01T10:00:00Z");

    private final ChatRepository chats = mock(ChatRepository.class);
    private final ChatMessageRepository messages = mock(ChatMessageRepository.class);
    private final ChatReadRepository reads = mock(ChatReadRepository.class);
    private final UserQueryService users = mock(UserQueryService.class);
    private final DomainEventPublisher events = mock(DomainEventPublisher.class);
    private final CommunityService service = new CommunityService(
            chats, messages, reads, users, mock(CourseQueryService.class), events, Clock.fixed(NOW, ZoneOffset.UTC));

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

    @Test
    void should_tellOtherParticipant_when_directMessageSent() {
        when(chats.findById(7L)).thenReturn(Optional.of(direct));
        when(messages.save(any(ChatMessage.class))).thenAnswer(inv -> withId(inv.getArgument(0), 21L));

        service.send(1L, 7L, "Привет");

        ArgumentCaptor<DirectMessageSent> event = ArgumentCaptor.forClass(DirectMessageSent.class);
        verify(events).publish(event.capture());
        assertThat(event.getValue().senderId()).isEqualTo(1L);
        assertThat(event.getValue().recipientId()).isEqualTo(2L);
        assertThat(event.getValue().messageId()).isEqualTo(21L);
        assertThat(event.getValue().body()).isEqualTo("Привет");
    }

    @Test
    void should_publishNothing_when_messageSentToGroupChat() {
        Chat group = new ChatFactory().groupChat(5L, NOW);
        when(chats.findById(8L)).thenReturn(Optional.of(group));
        when(users.getById(1L)).thenReturn(new UserView(1L, "a@flow.kg", "Анна", Role.STUDENT, 5L));
        when(messages.save(any(ChatMessage.class))).thenAnswer(inv -> withId(inv.getArgument(0), 22L));

        service.send(1L, 8L, "Всем привет");

        verify(events, never()).publish(any());
    }

    private static ChatMessage withId(ChatMessage m, long id) {
        ReflectionTestUtils.setField(m, "id", id);
        return m;
    }

    private static ChatMessage message(long id) {
        ChatMessage m = new ChatMessage(7L, 2L, "hi", NOW);
        ReflectionTestUtils.setField(m, "id", id);
        return m;
    }
}
