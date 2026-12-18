package app.flow.community.domain.event;

import app.flow.shared.domain.DomainEvent;
import java.time.Instant;

/** A message was sent in a direct chat; {@code recipientId} is the other participant. Group chats publish nothing. */
public record DirectMessageSent(
        Long chatId, Long messageId, Long senderId, Long recipientId, String body, Instant occurredAt)
        implements DomainEvent {}
