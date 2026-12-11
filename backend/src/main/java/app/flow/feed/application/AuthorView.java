package app.flow.feed.application;

/** A recommended author with the reason score of the strategy. */
public record AuthorView(Long id, String fullName, long score) {}
