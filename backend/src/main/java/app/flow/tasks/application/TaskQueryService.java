package app.flow.tasks.application;

import app.flow.learning.application.CourseView;
import app.flow.shared.application.PageResult;
import app.flow.shared.error.NotFoundException;
import app.flow.tasks.domain.Submission;
import app.flow.tasks.domain.Task;
import app.flow.tasks.domain.TaskAssignment;
import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskRepository;
import app.flow.tasks.domain.TaskStatus;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Read side of tasks. Each list is built with a fixed number of queries (page, assignees, courses, names), never
 * one query per card.
 */
@Service
public class TaskQueryService {

    private final TaskRepository tasks;
    private final PeopleGateway people;
    private final LearningGateway learning;
    private final Clock clock;

    public TaskQueryService(TaskRepository tasks, PeopleGateway people, LearningGateway learning, Clock clock) {
        this.tasks = tasks;
        this.people = people;
        this.learning = learning;
        this.clock = clock;
    }

    /**
     * "Мои задачи". {@code kinds} empty or {@code null} = every kind; {@code done}: {@code null} = all,
     * {@code true} = only finished («Выполненные»), {@code false} = only open ones.
     */
    @Transactional(readOnly = true)
    public PageResult<StudentTaskView> myTasks(
            Long studentId, Collection<TaskKind> kinds, Boolean done, int page, int size) {
        Set<TaskKind> kindFilter =
                kinds == null || kinds.isEmpty() ? EnumSet.allOf(TaskKind.class) : EnumSet.copyOf(kinds);
        Set<TaskStatus> statusFilter = statusFilter(done);

        List<TaskAssignment> own = tasks.findAssignmentsOfStudent(studentId, kindFilter, statusFilter, page, size);
        List<Task> pageTasks = own.stream().map(TaskAssignment::getTask).toList();
        Map<Long, List<Long>> assignees = assigneesOf(pageTasks);
        Map<Long, CourseView> courses = coursesOf(pageTasks);
        Set<Long> personIds = new HashSet<>();
        pageTasks.forEach(t -> personIds.add(t.getAuthorId()));
        assignees.values().forEach(personIds::addAll);
        Map<Long, String> names = people.namesOf(personIds);
        Instant now = clock.instant();

        List<StudentTaskView> views = own.stream()
                .map(a -> {
                    Task t = a.getTask();
                    return new StudentTaskView(
                            t.getId(),
                            t.kind(),
                            t.getTitle(),
                            t.getCourseOfferingId(),
                            subjectName(courses, t),
                            t.getDeadline(),
                            !a.isDone() && t.isOverdueAt(now),
                            a.getStatus(),
                            a.getScore(),
                            t.getMaxScore(),
                            person(t.getAuthorId(), names),
                            assignees.getOrDefault(t.getId(), List.of()).stream()
                                    .map(id -> person(id, names))
                                    .toList());
                })
                .toList();
        long total = tasks.countAssignmentsOfStudent(studentId, kindFilter, statusFilter);
        return new PageResult<>(views, page, size, total);
    }

    /** Tasks the user created, newest first, with how many students have submitted and finished. */
    @Transactional(readOnly = true)
    public PageResult<AuthoredTaskView> authoredTasks(Long authorId, int page, int size) {
        List<Task> found = tasks.findByAuthor(authorId, page, size);
        Map<Long, List<TaskAssignment>> byTask =
                tasks.findAssignmentsOfTasks(found.stream().map(Task::getId).toList()).stream()
                        .collect(Collectors.groupingBy(a -> a.getTask().getId()));
        Map<Long, CourseView> courses = coursesOf(found);

        List<AuthoredTaskView> views = found.stream()
                .map(t -> {
                    List<TaskAssignment> all = byTask.getOrDefault(t.getId(), List.of());
                    return new AuthoredTaskView(
                            t.getId(),
                            t.kind(),
                            t.getTitle(),
                            t.getCourseOfferingId(),
                            subjectName(courses, t),
                            t.getDeadline(),
                            all.size(),
                            count(all, TaskStatus.SUBMITTED),
                            count(all, TaskStatus.DONE));
                })
                .toList();
        return new PageResult<>(views, page, size, tasks.countByAuthor(authorId));
    }

    /**
     * One task for its author or one of its students; anybody else gets 404 (the task's existence is not
     * revealed). Students see their teammates' statuses but only their own score.
     */
    @Transactional(readOnly = true)
    public TaskDetailsView details(Long viewerId, Long taskId) {
        Task task = tasks.findById(taskId)
                .filter(t ->
                        t.isAuthoredBy(viewerId) || t.findAssignment(viewerId).isPresent())
                .orElseThrow(() -> new NotFoundException("Задача " + taskId + " не найдена"));
        boolean author = task.isAuthoredBy(viewerId);

        Set<Long> ids = new HashSet<>();
        ids.add(task.getAuthorId());
        task.getAssignments().forEach(a -> ids.add(a.getStudentId()));
        Map<Long, String> names = people.namesOf(ids);
        String subject = task.getCourseOfferingId() == null
                ? null
                : learning.course(task.getCourseOfferingId()).subjectName();

        List<AssignmentView> assignments = task.getAssignments().stream()
                .map(a -> {
                    boolean visible = author || a.getStudentId().equals(viewerId);
                    Submission submission = visible ? a.getSubmission() : Submission.NONE;
                    return new AssignmentView(
                            person(a.getStudentId(), names),
                            a.getStatus(),
                            visible ? a.getScore() : null,
                            submission.link(),
                            submission.comment());
                })
                .toList();
        return new TaskDetailsView(
                task.getId(),
                task.kind(),
                task.getTitle(),
                task.getDescription(),
                task.getCourseOfferingId(),
                subject,
                task.getLessonId(),
                task.getDeadline(),
                task.requiresReview(),
                task.getMaxScore(),
                person(task.getAuthorId(), names),
                assignments);
    }

    /** Title, kind and author of a task, for other modules; 404 if it does not exist. */
    @Transactional(readOnly = true)
    public TaskSummaryView summary(Long taskId) {
        Task task = tasks.findById(taskId).orElseThrow(() -> new NotFoundException("Задача " + taskId + " не найдена"));
        return new TaskSummaryView(task.getId(), task.kind(), task.getTitle(), task.getAuthorId());
    }

    /** Task id of an assignment, for other modules that only know the assignment. */
    @Transactional(readOnly = true)
    public Long taskIdOfAssignment(Long assignmentId) {
        return tasks.findAssignmentById(assignmentId)
                .map(a -> a.getTask().getId())
                .orElseThrow(() -> new NotFoundException("Назначение " + assignmentId + " не найдено"));
    }

    /**
     * Work still on the student's side ({@code TODO}, {@code IN_PROGRESS}) whose deadline is later than {@code now}
     * and at most {@code window} away. Handed-in and finished work is left out: there is nothing to remind about.
     */
    @Transactional(readOnly = true)
    public List<DueAssignmentView> dueWithin(Duration window) {
        Instant now = clock.instant();
        return tasks
                .findAssignmentsDueBetween(EnumSet.of(TaskStatus.TODO, TaskStatus.IN_PROGRESS), now, now.plus(window))
                .stream()
                .map(a -> new DueAssignmentView(
                        a.getTask().getId(),
                        a.getId(),
                        a.getStudentId(),
                        a.getTask().getTitle(),
                        a.getTask().getDeadline()))
                .toList();
    }

    private static Set<TaskStatus> statusFilter(Boolean done) {
        if (done == null) {
            return EnumSet.allOf(TaskStatus.class);
        }
        return done ? EnumSet.of(TaskStatus.DONE) : EnumSet.complementOf(EnumSet.of(TaskStatus.DONE));
    }

    private Map<Long, List<Long>> assigneesOf(List<Task> pageTasks) {
        return tasks.findAssignmentsOfTasks(pageTasks.stream().map(Task::getId).toList()).stream()
                .collect(Collectors.groupingBy(
                        a -> a.getTask().getId(),
                        Collectors.mapping(TaskAssignment::getStudentId, Collectors.toList())));
    }

    private Map<Long, CourseView> coursesOf(List<Task> list) {
        Set<Long> ids = list.stream()
                .map(Task::getCourseOfferingId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        return ids.isEmpty() ? Map.of() : learning.coursesByIds(ids);
    }

    private static String subjectName(Map<Long, CourseView> courses, Task task) {
        CourseView course = task.getCourseOfferingId() == null ? null : courses.get(task.getCourseOfferingId());
        return course == null ? null : course.subjectName();
    }

    private static PersonView person(Long id, Map<Long, String> names) {
        return new PersonView(id, names.get(id));
    }

    private static int count(List<TaskAssignment> assignments, TaskStatus status) {
        return (int) assignments.stream().filter(a -> a.getStatus() == status).count();
    }
}
