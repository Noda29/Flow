package app.flow.notification.application;

import app.flow.assistant.domain.event.RiskBecameHigh;
import app.flow.identity.application.UserQueryService;
import app.flow.notification.domain.Notification;
import app.flow.notification.domain.NotificationFactory;
import app.flow.notification.domain.NotificationRepository;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.NotFoundException;
import app.flow.tasks.application.TaskQueryService;
import app.flow.tasks.application.TaskSummaryView;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.event.AssignmentStatusChanged;
import app.flow.tasks.domain.event.TaskCreated;
import java.time.Clock;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns domain events into notifications and serves the bell. Rule for recipients: nobody is notified about their
 * own action (so a personal task, created by the student for themselves, notifies nobody).
 */
@Service
public class NotificationService {

    private final NotificationRepository notifications;
    private final TaskQueryService tasks;
    private final UserQueryService users;
    private final Clock clock;
    private final NotificationFactory factory = new NotificationFactory();

    public NotificationService(
            NotificationRepository notifications, TaskQueryService tasks, UserQueryService users, Clock clock) {
        this.notifications = notifications;
        this.tasks = tasks;
        this.users = users;
        this.clock = clock;
    }

    // --- from events ----------------------------------------------------------------------------------------------

    @Transactional
    public int onTaskCreated(TaskCreated event) {
        List<Long> recipients = event.studentIds().stream()
                .filter(id -> !Objects.equals(id, event.authorId()))
                .toList();
        if (recipients.isEmpty()) {
            return 0;
        }
        TaskSummaryView task = tasks.summary(event.taskId());
        notifications.saveAll(recipients.stream()
                .map(id -> factory.newTask(id, task.taskId(), task.title(), clock.instant()))
                .toList());
        return recipients.size();
    }

    /** Hand-in goes to the author; the reviewer's decision goes to the student. Other moves notify nobody. */
    @Transactional
    public boolean onStatusChanged(AssignmentStatusChanged event) {
        TaskSummaryView task = tasks.summary(event.taskId());
        Notification notification = null;
        if (event.to() == TaskStatus.SUBMITTED) {
            String student = users.getById(event.studentId()).fullName();
            notification =
                    factory.workSubmitted(task.authorId(), task.taskId(), task.title(), student, clock.instant());
        } else if (event.from() == TaskStatus.SUBMITTED && event.to() == TaskStatus.DONE) {
            notification = factory.workAccepted(event.studentId(), task.taskId(), task.title(), clock.instant());
        } else if (event.from() == TaskStatus.SUBMITTED && event.to() == TaskStatus.IN_PROGRESS) {
            notification = factory.workReturned(event.studentId(), task.taskId(), task.title(), clock.instant());
        }
        if (notification == null || notification.isFor(actorOf(event, task))) {
            return false;
        }
        notifications.save(notification);
        return true;
    }

    @Transactional
    public void onRiskBecameHigh(RiskBecameHigh event) {
        TaskSummaryView task = tasks.summary(tasks.taskIdOfAssignment(event.assignmentId()));
        notifications.save(factory.highRisk(event.studentId(), task.taskId(), task.title(), clock.instant()));
    }

    // --- the bell -------------------------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    public PageResult<NotificationView> list(Long userId, boolean unreadOnly, int page, int size) {
        return new PageResult<>(
                        notifications.findPage(userId, unreadOnly, page, size),
                        page,
                        size,
                        notifications.countFor(userId, unreadOnly))
                .map(NotificationView::of);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long userId) {
        return notifications.countFor(userId, true);
    }

    /** 404 for somebody else's notification (its existence is not revealed). */
    @Transactional
    public NotificationView markRead(Long userId, Long notificationId) {
        Notification notification = notifications
                .findById(notificationId)
                .filter(n -> n.isFor(userId))
                .orElseThrow(() -> new NotFoundException("Уведомление " + notificationId + " не найдено"));
        notification.markRead(clock.instant());
        return NotificationView.of(notification);
    }

    @Transactional
    public int markAllRead(Long userId) {
        List<Notification> unread = notifications.findUnread(userId);
        unread.forEach(n -> n.markRead(clock.instant()));
        return unread.size();
    }

    // The student moves to SUBMITTED; the reviewer (author) makes every other move that notifies.
    private static Long actorOf(AssignmentStatusChanged event, TaskSummaryView task) {
        return event.to() == TaskStatus.SUBMITTED ? event.studentId() : task.authorId();
    }
}
