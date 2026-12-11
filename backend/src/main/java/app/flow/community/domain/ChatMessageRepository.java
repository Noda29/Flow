package app.flow.community.domain;

import java.util.Collection;
import java.util.List;

public interface ChatMessageRepository {

    <M extends ChatMessage> M save(M message);

    /** Messages with id greater than {@code afterId}, oldest first (polling). */
    List<ChatMessage> findAfter(Long chatId, long afterId, int limit);

    /** The newest {@code limit} messages, returned oldest first (opening a chat). */
    List<ChatMessage> findLatest(Long chatId, int limit);

    /** The last message of each chat that has one. */
    List<ChatMessage> findLastOfChats(Collection<Long> chatIds);
}
