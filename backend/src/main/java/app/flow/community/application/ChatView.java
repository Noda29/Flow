package app.flow.community.application;

import app.flow.community.domain.ChatKind;
import java.time.Instant;

/** A chat in the list: group code or the other person's name, and the last message. */
public record ChatView(Long id, ChatKind kind, String title, String lastMessage, Instant lastMessageAt) {}
