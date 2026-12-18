package app.flow.notification.domain;

import java.util.List;
import java.util.Optional;

/** Domain port; Spring Data in {@code notification.infra}. */
public interface NotificationRepository {

    <N extends Notification> N save(N notification);

    <N extends Notification> List<N> saveAll(Iterable<N> notifications);

    /**
     * Inserts the notification unless the table already holds its duplicate, as decided by the partial unique
     * indexes (one deadline reminder per task, one unread line per chat or post). Safe to call again and again, also
     * from two instances at once. Returns whether a row was inserted.
     */
    boolean saveIfAbsent(Notification notification);

    Optional<Notification> findById(Long id);

    /** Newest first; {@code unreadOnly} limits to unread ones. */
    List<Notification> findPage(Long recipientId, boolean unreadOnly, int page, int size);

    long countFor(Long recipientId, boolean unreadOnly);

    List<Notification> findUnread(Long recipientId);
}
