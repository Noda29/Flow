package app.flow.notification.application;

import app.flow.assistant.domain.event.RiskBecameHigh;
import app.flow.community.domain.event.DirectMessageSent;
import app.flow.feed.domain.event.PostCommented;
import app.flow.identity.application.UserQueryService;
import app.flow.notification.domain.Notification;
import app.flow.notification.domain.NotificationFactory;
import app.flow.notification.domain.NotificationRepository;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.NotFoundException;
import app.flow.tasks.application.DueAssignmentView;
import app.flow.tasks.application.TaskQueryService;
import app.flow.tasks.application.TaskSummaryView;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.event.AssignmentGraded;
import app.flow.tasks.domain.event.AssignmentStatusChanged;
import app.flow.tasks.domain.event.TaskCreated;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Turns domain events into notifications and serves the bell. Rule for recipients: nobody is notified about their
 * own action (so a personal task, created by the student for themselves, notifies nobody).
 *
 * <p>Notifications that could repeat (deadline reminders, messages, comments) go through
 * {@link NotificationRepository#saveIfAbsent}: the unique indexes of the table decide what is a duplicate.
 */
@Service
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);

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

    /** The grader is the task's author, never the student, but the rule "not about one's own action" still holds. */
    @Transactional
    public boolean onAssignmentGraded(AssignmentGraded event) {
        if (Objects.equals(event.graderId(), event.studentId())) {
            return false;
        }
        TaskSummaryView task = tasks.summary(event.taskId());
        notifications.save(factory.taskGraded(
                event.studentId(), task.taskId(), task.title(), event.score(), event.maxScore(), clock.instant()));
        return true;
    }

    /** At most one unread line per chat: further messages are skipped until the recipient reads it. */
    @Transactional
    public boolean onDirectMessage(DirectMessageSent event) {
        if (Objects.equals(event.senderId(), event.recipientId())) {
            return false;
        }
        String sender = users.getById(event.senderId()).fullName();
        return notifications.saveIfAbsent(
                factory.newMessage(event.recipientId(), event.chatId(), sender, event.body(), clock.instant()));
    }

    /** The post's author hears about comments of others, at most one unread line per post. */
    @Transactional
    public boolean onPostCommented(PostCommented event) {
        if (Objects.equals(event.commenterId(), event.postAuthorId())) {
            return false;
        }
        String commenter = users.getById(event.commenterId()).fullName();
        return notifications.saveIfAbsent(
                factory.newComment(event.postAuthorId(), event.postId(), commenter, event.body(), clock.instant()));
    }

    // --- by schedule ----------------------------------------------------------------------------------------------

    /**
     * Reminds students of work due within {@code window}. Idempotent: a student gets one reminder per task, however
     * often this runs (the unique index {@code ux_notifications_deadline_soon} skips repeats). Returns how many new
     * reminders were created.
     */
    @Transactional
    public int remindApproachingDeadlines(Duration window) {
        Instant now = clock.instant();
        int created = 0;
        for (DueAssignmentView due : tasks.dueWithin(window)) {
            if (notifications.saveIfAbsent(factory.deadlineSoon(due.studentId(), due.taskId(), due.title(), now))) {
                created++;
            }
        }
        log.info("Deadline reminders: {} new", created);
        return created;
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
