package app.flow.community.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.Map;

/** Domain port for read markers and unread counters. */
public interface ChatReadRepository {

    /** Moves the marker forward to {@code messageId} (creating it if needed); never moves it back. */
    void advance(Long chatId, Long userId, long messageId, Instant now);

    /** Unread messages per chat in one query: other authors' messages above the marker (no
     * marker means nothing read yet). Chats with none are absent. */
    Map<Long, Integer> unreadCounts(Long userId, Collection<Long> chatIds);
}
