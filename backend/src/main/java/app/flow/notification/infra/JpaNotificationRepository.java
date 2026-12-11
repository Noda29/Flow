package app.flow.notification.infra;

import app.flow.notification.domain.Notification;
import app.flow.notification.domain.NotificationRepository;
import java.util.List;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface JpaNotificationRepository extends JpaRepository<Notification, Long>, NotificationRepository {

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
