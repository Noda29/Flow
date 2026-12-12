package app.flow.notification.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.assistant.domain.event.RiskBecameHigh;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.application.UserView;
import app.flow.identity.domain.Role;
import app.flow.notification.domain.Notification;
import app.flow.notification.domain.NotificationRepository;
import app.flow.notification.domain.NotificationType;
import app.flow.shared.error.NotFoundException;
import app.flow.tasks.application.TaskQueryService;
import app.flow.tasks.application.TaskSummaryView;
import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.event.AssignmentStatusChanged;
import app.flow.tasks.domain.event.TaskCreated;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

class NotificationServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final long TEACHER = 3L;
    private static final long ANNA = 7L;
    private static final long BORIS = 8L;

    private final NotificationRepository repository = mock(NotificationRepository.class);
    private final TaskQueryService tasks = mock(TaskQueryService.class);
    private final UserQueryService users = mock(UserQueryService.class);
    private final NotificationService service =
            new NotificationService(repository, tasks, users, Clock.fixed(NOW, ZoneOffset.UTC));

    @BeforeEach
    void setUp() {
        when(tasks.summary(1L)).thenReturn(new TaskSummaryView(1L, TaskKind.TEACHER, "Эссе", TEACHER));
        when(tasks.summary(2L)).thenReturn(new TaskSummaryView(2L, TaskKind.PERSONAL, "Своё", ANNA));
        when(users.getById(ANNA)).thenReturn(new UserView(ANNA, "a@flow.kg", "Анна", Role.STUDENT, 11L));
        when(repository.save(any(Notification.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    @SuppressWarnings("unchecked")
    void should_notifyEveryAssignedStudent_when_teacherCreatesTask() {
        int sent = service.onTaskCreated(new TaskCreated(1L, TaskKind.TEACHER, TEACHER, List.of(ANNA, BORIS), NOW));

        ArgumentCaptor<List<Notification>> saved = ArgumentCaptor.forClass(List.class);
        verify(repository).saveAll(saved.capture());
        assertThat(sent).isEqualTo(2);
        assertThat(saved.getValue()).extracting(Notification::getRecipientId).containsExactly(ANNA, BORIS);
        assertThat(saved.getValue()).allSatisfy(n -> assertThat(n.getType()).isEqualTo(NotificationType.NEW_TASK));
    }

    @Test
    void should_notifyNobody_when_studentCreatesOwnTask() {
        assertThat(service.onTaskCreated(new TaskCreated(2L, TaskKind.PERSONAL, ANNA, List.of(ANNA), NOW)))
                .isZero();
        verify(repository, never()).saveAll(any());
    }

    @Test
    void should_tellAuthor_when_studentSubmits() {
        assertThat(service.onStatusChanged(change(1L, TaskStatus.IN_PROGRESS, TaskStatus.SUBMITTED)))
                .isTrue();

        assertThat(saved().getRecipientId()).isEqualTo(TEACHER);
        assertThat(saved().getType()).isEqualTo(NotificationType.WORK_SUBMITTED);
    }

    @Test
    void should_tellStudent_when_reviewerAcceptsOrReturns() {
        service.onStatusChanged(change(1L, TaskStatus.SUBMITTED, TaskStatus.DONE));
        assertThat(saved().getType()).isEqualTo(NotificationType.WORK_ACCEPTED);
        assertThat(saved().getRecipientId()).isEqualTo(ANNA);
    }

    @Test
    void should_tellStudent_when_workReturned() {
        service.onStatusChanged(change(1L, TaskStatus.SUBMITTED, TaskStatus.IN_PROGRESS));

        assertThat(saved().getType()).isEqualTo(NotificationType.WORK_RETURNED);
    }

    @Test
    void should_stayQuiet_when_studentOnlyStartsOrFinishesOwnWork() {
        assertThat(service.onStatusChanged(change(1L, TaskStatus.TODO, TaskStatus.IN_PROGRESS)))
                .isFalse();
        assertThat(service.onStatusChanged(change(2L, TaskStatus.IN_PROGRESS, TaskStatus.DONE)))
                .isFalse();
        verify(repository, never()).save(any());
    }

    @Test
    void should_warnStudent_when_riskBecameHigh() {
        when(tasks.taskIdOfAssignment(10L)).thenReturn(1L);

        service.onRiskBecameHigh(new RiskBecameHigh(10L, ANNA, 0.8, NOW));

        assertThat(saved().getType()).isEqualTo(NotificationType.HIGH_RISK);
        assertThat(saved().getTaskId()).isEqualTo(1L);
    }

    @Test
    void should_hideOthersNotification_when_markingRead() {
        Notification foreign = new Notification(BORIS, NotificationType.NEW_TASK, "x", null, null, NOW);
        when(repository.findById(5L)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.markRead(ANNA, 5L)).isInstanceOf(NotFoundException.class);
        assertThat(foreign.isRead()).isFalse();
    }

    @Test
    void should_markEveryUnread_when_readAll() {
        List<Notification> unread = List.of(
                new Notification(ANNA, NotificationType.NEW_TASK, "a", null, null, NOW),
                new Notification(ANNA, NotificationType.NEW_TASK, "b", null, null, NOW));
        when(repository.findUnread(ANNA)).thenReturn(unread);

        assertThat(service.markAllRead(ANNA)).isEqualTo(2);
        assertThat(unread).allSatisfy(n -> assertThat(n.isRead()).isTrue());
    }

    private static AssignmentStatusChanged change(long task, TaskStatus from, TaskStatus to) {
        return new AssignmentStatusChanged(task, 100L, ANNA, from, to, NOW);
    }

    private Notification saved() {
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(repository, atLeastOnce()).save(captor.capture());
        return captor.getValue();
    }
}
