package app.flow.tasks.domain;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Domain port for the task aggregate; implemented by Spring Data in {@code tasks.infra}. Assignments belong to the
 * aggregate, so they are read and saved through it (no separate assignment repository).
 *
 * <p>Filters take non-empty sets ("all kinds" = every {@link TaskKind}), which keeps the queries free of optional
 * parameters.
 */
public interface TaskRepository {

    <T extends Task> T save(T task);

    /**
     * Saves and flushes at once: the status trigger must see every transition as its own UPDATE, and a broken
     * constraint should surface inside the calling service.
     */
    <T extends Task> T saveAndFlush(T task);

    Optional<Task> findById(Long id);

    void delete(Task task);

    /**
     * "My tasks": a student's assignments with their task loaded, nearest deadline first (no deadline last), then
     * newest.
     */
    List<TaskAssignment> findAssignmentsOfStudent(
            Long studentId, Set<TaskKind> kinds, Set<TaskStatus> statuses, int page, int size);

    long countAssignmentsOfStudent(Long studentId, Set<TaskKind> kinds, Set<TaskStatus> statuses);

    /** Tasks the user created, newest first. */
    List<Task> findByAuthor(Long authorId, int page, int size);

    long countByAuthor(Long authorId);

    /** All assignments of the given tasks in one query (e.g. team members shown as avatars). */
    List<TaskAssignment> findAssignmentsOfTasks(Collection<Long> taskIds);

    Optional<TaskAssignment> findAssignmentById(Long assignmentId);

    /**
     * Assignments in one of the {@code statuses} whose task deadline lies in {@code (after, until]}, with their task
     * loaded, nearest deadline first (deadline reminders).
     */
    List<TaskAssignment> findAssignmentsDueBetween(Set<TaskStatus> statuses, Instant after, Instant until);

    /** Every task of a course with its assignments loaded, oldest first (used for course grades). */
    List<Task> findByCourseWithAssignments(Long courseOfferingId);
}
