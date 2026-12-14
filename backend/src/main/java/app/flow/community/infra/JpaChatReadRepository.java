package app.flow.community.infra;

import app.flow.community.domain.ChatReadMarker;
import app.flow.community.domain.ChatReadRepository;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JpaChatReadRepository extends JpaRepository<ChatReadMarker, Long>, ChatReadRepository {

    interface UnreadRow {
        Long getChatId();

        Long getUnread();
    }

    @Override
    @Modifying
    @Query(value = """
                    INSERT INTO chat_read_markers (chat_id, user_id, last_read_message_id, updated_at)
                    VALUES (:chatId, :userId, :messageId, :now)
                    ON CONFLICT (chat_id, user_id) DO UPDATE
                        SET last_read_message_id = GREATEST(chat_read_markers.last_read_message_id,
                                                            EXCLUDED.last_read_message_id),
                            updated_at = EXCLUDED.updated_at
                        WHERE chat_read_markers.last_read_message_id < EXCLUDED.last_read_message_id
                    """, nativeQuery = true)
    void advance(
            @Param("chatId") Long chatId,
            @Param("userId") Long userId,
            @Param("messageId") long messageId,
            @Param("now") Instant now);

    @Override
    default Map<Long, Integer> unreadCounts(Long userId, Collection<Long> chatIds) {
        if (chatIds.isEmpty()) {
            return Map.of();
        }
        return queryUnread(userId, chatIds).stream()
                .collect(Collectors.toMap(UnreadRow::getChatId, r -> Math.toIntExact(r.getUnread())));
    }

    @Query(value = """
                    SELECT m.chat_id AS chatId, count(*) AS unread
                    FROM chat_messages m
                             LEFT JOIN chat_read_markers r ON r.chat_id = m.chat_id AND r.user_id = :userId
                    WHERE m.chat_id IN (:chatIds)
                      AND m.id > COALESCE(r.last_read_message_id, 0)
                      AND m.author_id <> :userId
                    GROUP BY m.chat_id
                    """, nativeQuery = true)
    List<UnreadRow> queryUnread(@Param("userId") Long userId, @Param("chatIds") Collection<Long> chatIds);
}
