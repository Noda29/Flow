package app.flow.notification.infra;

import app.flow.notification.domain.Notification;
import app.flow.notification.domain.NotificationRepository;
import java.time.Instant;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JpaNotificationRepository extends JpaRepository<Notification, Long>, NotificationRepository {

    @Override
    default boolean saveIfAbsent(Notification n) {
        return insertOrSkip(
                        n.getRecipientId(),
                        n.getType().name(),
                        n.getTitle(),
                        n.getBody(),
                        n.getTaskId(),
                        n.getChatId(),
                        n.getPostId(),
                        n.getCreatedAt())
                > 0;
    }

    // ON CONFLICT DO NOTHING without a target skips the row on any unique index of the table; the only ones that can
    // fire are the partial indexes ux_notifications_* (V19). CASTs give the nullable parameters a type.
    @Modifying
    @Query(value = """
                    INSERT INTO notifications (recipient_id, type, title, body, task_id, chat_id, post_id, created_at)
                    VALUES (:recipientId, CAST(:type AS varchar), :title, CAST(:body AS varchar),
                            CAST(:taskId AS bigint), CAST(:chatId AS bigint), CAST(:postId AS bigint), :createdAt)
                    ON CONFLICT DO NOTHING
                    """, nativeQuery = true)
    int insertOrSkip(
            @Param("recipientId") Long recipientId,
            @Param("type") String type,
            @Param("title") String title,
            @Param("body") String body,
            @Param("taskId") Long taskId,
            @Param("chatId") Long chatId,
            @Param("postId") Long postId,
            @Param("createdAt") Instant createdAt);

    @Override
    default List<Notification> findPage(Long recipientId, boolean unreadOnly, int page, int size) {
        return queryPage(recipientId, unreadOnly, PageRequest.of(page, size));
    }

    @Query("""
            select n from Notification n
            where n.recipientId = :recipientId and (:unreadOnly = false or n.readAt is null)
            order by n.createdAt desc, n.id desc
            """)
    List<Notification> queryPage(
            @Param("recipientId") Long recipientId, @Param("unreadOnly") boolean unreadOnly, Pageable pageable);

    @Override
    @Query("""
            select count(n) from Notification n
            where n.recipientId = :recipientId and (:unreadOnly = false or n.readAt is null)
            """)
    long countFor(@Param("recipientId") Long recipientId, @Param("unreadOnly") boolean unreadOnly);

    @Override
    @Query("select n from Notification n where n.recipientId = :recipientId and n.readAt is null")
    List<Notification> findUnread(@Param("recipientId") Long recipientId);
}
