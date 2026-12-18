package app.flow.feed.domain.event;

import app.flow.shared.domain.DomainEvent;
import java.time.Instant;

/** Somebody commented on a post (possibly its own author: listeners decide whom to tell). */
public record PostCommented(
        Long postId, Long commentId, Long postAuthorId, Long commenterId, String body, Instant occurredAt)
        implements DomainEvent {}
