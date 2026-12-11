package app.flow.community.application;

import java.time.Instant;

public record MessageView(Long id, Long chatId, Long authorId, String authorName, String body, Instant createdAt) {}
