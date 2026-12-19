package app.flow.tasks.application;

import app.flow.identity.application.UserView;
import app.flow.learning.application.CourseView;
import app.flow.shared.domain.DomainEventPublisher;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import app.flow.tasks.domain.Submission;
import app.flow.tasks.domain.Task;
import app.flow.tasks.domain.TaskAssignment;
import app.flow.tasks.domain.TaskDraft;
import app.flow.tasks.domain.TaskFactory;
import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskRepository;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.event.AssignmentGraded;
import app.flow.tasks.domain.event.AssignmentStatusChanged;
import app.flow.tasks.domain.event.TaskCreated;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Commands on tasks: creating them and moving assignments through their statuses. Decides who may do what; the
 * rules of the task itself live in the domain. Every status change is saved with {@code saveAndFlush}, so the
 * database trigger sees each transition as its own UPDATE.
 *
 * <p>Publishes {@link TaskCreated}, {@link AssignmentStatusChanged} and {@link AssignmentGraded}; listeners in other
 * modules (risk, notifications) react after the commit.
 */
@Service
public class TaskService {

    private static final Logger log = LoggerFactory.getLogger(TaskService.class);

    private final TaskRepository tasks;
    private final PeopleGateway people;
    private final LearningGateway learning;
    private final DomainEventPublisher events;
    private final Clock clock;
    private final TaskFactory factory = new TaskFactory();

    public TaskService(
            TaskRepository tasks,
            PeopleGateway people,
            LearningGateway learning,
            DomainEventPublisher events,
            Clock clock) {
        this.tasks = tasks;
        this.people = people;
        this.learning = learning;
        this.events = events;
        this.clock = clock;
    }

    // --- creation -------------------------------------------------------------------------------------------------

    /** A student's own task. A course, if given, must be one of the student's group. */
    @Transactional
    public Long createPersonal(Long studentId, CreatePersonalTaskCommand command) {
        UserView student = people.requireStudent(studentId);
        if (command.courseId() != null) {
            learning.requireStudiedBy(command.courseId(), student);
        }
        TaskDraft draft = new TaskDraft(
                command.title(),
                command.description(),
                studentId,
                command.courseId(),
                null,
                command.deadline(),
                null,
                null,
                null,
                clock.instant());
        return save(factory.create(TaskKind.PERSONAL, draft));
    }

    /**
     * A teacher or group task within a course taught by {@code teacherId}. Without {@code studentIds} the whole
     * group of the course is assigned; given ids must all be students of that group. A lesson, if given, must be a
     * graded lesson of the course.
     */
    @Transactional
    public Long createCourseTask(Long teacherId, TaskKind kind, CreateCourseTaskCommand command) {
        if (command.courseId() == null) {
            throw new IllegalArgumentException("courseId must not be null");
        }
        CourseView course = learning.requireTaughtBy(command.courseId(), teacherId);
        if (command.lessonId() != null && !learning.isGradedLessonOf(command.lessonId(), course.id())) {
            throw new IllegalArgumentException(
                    "Занятие " + command.lessonId() + " не является оцениваемым занятием этого курса");
        }
        TaskDraft draft = new TaskDraft(
                command.title(),
                command.description(),
                teacherId,
                course.id(),
                command.lessonId(),
                command.deadline(),
                assignees(course, command.studentIds()),
                command.maxScore(),
                command.weight(),
                clock.instant());
        Task task = factory.create(kind, draft);
        // Asked from the created task itself, so no switch on the kind here.
        if (!task.belongsToCourse()) {
            throw new IllegalArgumentException("Задачу вида " + kind + " создаёт студент, а не преподаватель");
        }
        return save(task);
    }

    // --- status changes -------------------------------------------------------------------------------------------

    /** The student takes the task, then hands it in (or finishes a personal task). */
    @Transactional
    public void advance(Long studentId, Long taskId) {
        advance(studentId, taskId, Submission.NONE);
    }

    /** The same step; a link and a comment may go with «Сдать на проверку» (400 with any other step). */
    @Transactional
    public void advance(Long studentId, Long taskId, Submission submission) {
        Task task = require(taskId);
        TaskAssignment own = task.findAssignment(studentId).orElseThrow(() -> notFound(taskId));
        change(task, own, () -> own.advanceByStudent(submission));
    }

    /** The author accepts a student's submitted work. */
    @Transactional
    public void accept(Long authorId, Long taskId, Long studentId) {
        onAssignmentAsAuthor(authorId, taskId, studentId, TaskAssignment::accept);
    }

    /** The author sends a student's submitted work back for rework. */
    @Transactional
    public void sendBack(Long authorId, Long taskId, Long studentId) {
        onAssignmentAsAuthor(authorId, taskId, studentId, TaskAssignment::sendBack);
    }

    /**
     * The author scores (or re-scores) a student's accepted work. Publishes {@link AssignmentGraded} when the score
     * changed, so the same score saved twice does not tell the student twice.
     */
    @Transactional
    public void grade(Long authorId, Long taskId, Long studentId, BigDecimal score) {
        Task task = require(taskId);
        TaskAssignment assignment = assignmentAsAuthor(authorId, task, studentId);
        BigDecimal before = assignment.getScore();
        change(task, assignment, () -> assignment.grade(score));
        BigDecimal after = assignment.getScore();
        if (before == null || before.compareTo(after) != 0) {
            events.publish(new AssignmentGraded(
                    task.getId(), assignment.getId(), studentId, authorId, after, task.getMaxScore(), clock.instant()));
        }
    }

    // --- helpers --------------------------------------------------------------------------------------------------

    private void onAssignmentAsAuthor(Long authorId, Long taskId, Long studentId, Consumer<TaskAssignment> action) {
        Task task = require(taskId);
        TaskAssignment assignment = assignmentAsAuthor(authorId, task, studentId);
        change(task, assignment, () -> action.accept(assignment));
    }

    private static TaskAssignment assignmentAsAuthor(Long authorId, Task task, Long studentId) {
        if (!task.isAuthoredBy(authorId)) {
            throw new ForbiddenException("Проверять задачу может только её автор");
        }
        return task.findAssignment(studentId)
                .orElseThrow(
                        () -> new NotFoundException("Студент " + studentId + " не назначен на задачу " + task.getId()));
    }

    // Domain state conflicts (wrong status) become 409; IllegalArgumentException stays a 400.
    private void change(Task task, TaskAssignment assignment, Runnable action) {
        TaskStatus before = assignment.getStatus();
        try {
            action.run();
        } catch (IllegalStateException ex) {
            throw new ConflictException(ex.getMessage());
        }
        tasks.saveAndFlush(task);
        if (assignment.getStatus() != before) {
            events.publish(new AssignmentStatusChanged(
                    task.getId(),
                    assignment.getId(),
                    assignment.getStudentId(),
                    before,
                    assignment.getStatus(),
                    clock.instant()));
        }
    }

    private List<Long> assignees(CourseView course, List<Long> requested) {
        List<Long> group = people.studentIdsOfGroup(course.groupId());
        if (requested == null) {
            return group;
        }
        Set<Long> outside = new HashSet<>(requested);
        outside.removeAll(group);
        outside.remove(null); // nulls are reported by the domain
        if (!outside.isEmpty()) {
            throw new IllegalArgumentException("Не студенты группы " + course.groupCode() + ": " + outside);
        }
        return requested;
    }

    private Long save(Task task) {
        Task saved = tasks.save(task);
        log.info("Task created: id={}, kind={}, author={}", saved.getId(), saved.kind(), saved.getAuthorId());
        events.publish(new TaskCreated(
                saved.getId(),
                saved.kind(),
                saved.getAuthorId(),
                saved.getAssignments().stream()
                        .map(TaskAssignment::getStudentId)
                        .toList(),
                clock.instant()));
        return saved.getId();
    }

    private Task require(Long taskId) {
        return tasks.findById(taskId).orElseThrow(() -> notFound(taskId));
    }

    private static NotFoundException notFound(Long taskId) {
        return new NotFoundException("Задача " + taskId + " не найдена");
    }
}
