package app.flow.tasks.infra;

import app.flow.tasks.domain.GroupTask;
import app.flow.tasks.domain.PersonalTask;
import app.flow.tasks.domain.Task;
import app.flow.tasks.domain.TaskAssignment;
import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskRepository;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.TeacherTask;
import java.time.Instant;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/**
 * Spring Data implementation of {@link TaskRepository}. The kind filter uses JPQL {@code type(t)}, which Hibernate
 * turns into a condition on the {@code kind} discriminator column.
 */
interface JpaTaskRepository extends JpaRepository<Task, Long>, TaskRepository {

    /** Discriminator classes per kind; the only place where infra needs to know the subtypes. */
    Map<TaskKind, Class<? extends Task>> CLASSES = classes();

    @Override
    default List<TaskAssignment> findAssignmentsOfStudent(
            Long studentId, Set<TaskKind> kinds, Set<TaskStatus> statuses, int page, int size) {
        return queryAssignmentsOfStudent(
                studentId, classesOf(kinds), requireNonEmpty(statuses), PageRequest.of(page, size));
    }

    @Query("""
            select a from TaskAssignment a join fetch a.task t
            where a.studentId = :studentId and type(t) in :types and a.status in :statuses
            order by t.deadline asc nulls last, t.id desc
            """)
    List<TaskAssignment> queryAssignmentsOfStudent(
            @Param("studentId") Long studentId,
            @Param("types") Collection<Class<? extends Task>> types,
            @Param("statuses") Collection<TaskStatus> statuses,
            Pageable pageable);

    @Override
    default long countAssignmentsOfStudent(Long studentId, Set<TaskKind> kinds, Set<TaskStatus> statuses) {
        return queryCountAssignmentsOfStudent(studentId, classesOf(kinds), requireNonEmpty(statuses));
    }

    @Query("""
            select count(a) from TaskAssignment a join a.task t
            where a.studentId = :studentId and type(t) in :types and a.status in :statuses
            """)
    long queryCountAssignmentsOfStudent(
            @Param("studentId") Long studentId,
            @Param("types") Collection<Class<? extends Task>> types,
            @Param("statuses") Collection<TaskStatus> statuses);

    @Override
    default List<Task> findByAuthor(Long authorId, int page, int size) {
        return findByAuthorId(authorId, PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "id")));
    }

    List<Task> findByAuthorId(Long authorId, Pageable pageable);

    long countByAuthorId(Long authorId);

    @Override
    default long countByAuthor(Long authorId) {
        return countByAuthorId(authorId);
    }

    @Override
    default List<TaskAssignment> findAssignmentsOfTasks(Collection<Long> taskIds) {
        return taskIds.isEmpty() ? List.of() : queryAssignmentsOfTasks(taskIds);
    }

    @Query("select a from TaskAssignment a where a.task.id in :taskIds order by a.task.id, a.id")
    List<TaskAssignment> queryAssignmentsOfTasks(@Param("taskIds") Collection<Long> taskIds);

    @Override
    @Query("select a from TaskAssignment a join fetch a.task where a.id = :id")
    Optional<TaskAssignment> findAssignmentById(@Param("id") Long assignmentId);

    @Override
    default List<TaskAssignment> findAssignmentsDueBetween(Set<TaskStatus> statuses, Instant after, Instant until) {
        return queryAssignmentsDueBetween(requireNonEmpty(statuses), after, until);
    }

    @Query("""
            select a from TaskAssignment a join fetch a.task t
            where a.status in :statuses and t.deadline > :after and t.deadline <= :until
            order by t.deadline, a.id
            """)
    List<TaskAssignment> queryAssignmentsDueBetween(
            @Param("statuses") Collection<TaskStatus> statuses,
            @Param("after") Instant after,
            @Param("until") Instant until);

    @Override
    @Query("""
            select distinct t from Task t left join fetch t.assignments
            where t.courseOfferingId = :courseId
            order by t.id
            """)
    List<Task> findByCourseWithAssignments(@Param("courseId") Long courseOfferingId);

    // An empty IN () is invalid SQL, and "no kinds" would be a caller bug anyway.
    private static List<Class<? extends Task>> classesOf(Set<TaskKind> kinds) {
        return requireNonEmpty(kinds).stream()
                .<Class<? extends Task>>map(CLASSES::get)
                .toList();
    }

    private static <E> Set<E> requireNonEmpty(Set<E> values) {
        if (values.isEmpty()) {
            throw new IllegalArgumentException("filter must not be empty");
        }
        return values;
    }

    private static Map<TaskKind, Class<? extends Task>> classes() {
        Map<TaskKind, Class<? extends Task>> map = new EnumMap<>(TaskKind.class);
        map.put(TaskKind.PERSONAL, PersonalTask.class);
        map.put(TaskKind.TEACHER, TeacherTask.class);
        map.put(TaskKind.GROUP, GroupTask.class);
        return Map.copyOf(map);
    }
}
