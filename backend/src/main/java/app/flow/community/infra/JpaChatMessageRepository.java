package app.flow.community.infra;

import app.flow.community.domain.ChatMessage;
import app.flow.community.domain.ChatMessageRepository;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JpaChatMessageRepository extends JpaRepository<ChatMessage, Long>, ChatMessageRepository {

    @Override
    default List<ChatMessage> findAfter(Long chatId, long afterId, int limit) {
        return queryAfter(chatId, afterId, Limit.of(limit));
    }

    @Query("select m from ChatMessage m where m.chatId = :chatId and m.id > :afterId order by m.id")
    List<ChatMessage> queryAfter(@Param("chatId") Long chatId, @Param("afterId") long afterId, Limit limit);

    @Override
    default List<ChatMessage> findLatest(Long chatId, int limit) {
        List<ChatMessage> newestFirst = new ArrayList<>(queryLatest(chatId, Limit.of(limit)));
        Collections.reverse(newestFirst);
        return newestFirst;
    }

    @Query("select m from ChatMessage m where m.chatId = :chatId order by m.id desc")
    List<ChatMessage> queryLatest(@Param("chatId") Long chatId, Limit limit);

    @Override
    default List<ChatMessage> findLastOfChats(Collection<Long> chatIds) {
        return chatIds.isEmpty() ? List.of() : queryLastOfChats(chatIds);
    }

    @Query("""
            select m from ChatMessage m
            where m.id in (select max(x.id) from ChatMessage x where x.chatId in :chatIds group by x.chatId)
            """)
    List<ChatMessage> queryLastOfChats(@Param("chatIds") Collection<Long> chatIds);
}
