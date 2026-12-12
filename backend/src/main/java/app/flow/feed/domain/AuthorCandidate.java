package app.flow.feed.domain;

/** A possible author to follow and how strongly the source recommends them (higher is better). */
public record AuthorCandidate(Long authorId, long score) {}
