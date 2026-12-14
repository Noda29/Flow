package app.flow.community.application;

import app.flow.community.domain.ChatKind;
import java.time.Instant;

/** A chat in the list: group code or the other person's name, the last message and how many messages
 * from other users the viewer has not read yet. */
public record ChatView(Long id, ChatKind kind, String title, String lastMessage, Instant lastMessageAt, int unread) {}
