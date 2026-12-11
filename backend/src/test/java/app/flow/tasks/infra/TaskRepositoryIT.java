package app.flow.tasks.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.IntegrationTest;
import app.flow.tasks.domain.GroupTask;
import app.flow.tasks.domain.PersonalTask;
import app.flow.tasks.domain.Task;
import app.flow.tasks.domain.TaskAssignment;
import app.flow.tasks.domain.TaskKind;
import app.flow.tasks.domain.TaskRepository;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.TeacherTask;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Every query of {@link TaskRepository} on known data in a real PostgreSQL. */
@IntegrationTest
@Transactional
class TaskRepositoryIT {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Set<TaskKind> ALL_KINDS = EnumSet.allOf(TaskKind.class);
    private static final Set<TaskStatus> ALL_STATUSES = EnumSet.allOf(TaskStatus.class);

    private final TaskRepository tasks;
    private final EntityManager entityManager;
    private final JdbcClient jdbc;

    private long anna;
    private long boris;
    private long teacher;
    private long ux;
    private long english;

    @Autowired
    TaskRepositoryIT(TaskRepository tasks, EntityManager entityManager, JdbcClient jdbc) {
        this.tasks = tasks;
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        anna = student("anna@flow.kg", group);
        boris = student("boris@flow.kg", group);
        teacher = id("""
                insert into users (role, email, password_hash, full_name, department)
                values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id""");
        ux = course(group, "UX-UI");
        english = course(group, "Английский язык");
    }

    @Test
    void should_returnStudentsAssignmentsByNearestDeadline_when_noFilter() {
        long late = tasks.save(teacherTask("Поздняя", ux, 10, anna, boris)).getId();
        long early = tasks.save(teacherTask("Ранняя", english, 2, anna)).getId();
        long noDeadline = tasks.save(personal("Без срока", anna, null)).getId();
        tasks.save(personal("Чужая", boris, null));
        flushAndClear();

        List<TaskAssignment> found = tasks.findAssignmentsOfStudent(anna, ALL_KINDS, ALL_STATUSES, 0, 10);

        assertThat(found).extracting(a -> a.getTask().getId()).containsExactly(early, late, noDeadline);
        assertThat(found).allSatisfy(a -> assertThat(a.getStudentId()).isEqualTo(anna));
        assertThat(entityManager
                        .getEntityManagerFactory()
                        .getPersistenceUnitUtil()
                        .isLoaded(found.getFirst(), "task"))
                .isTrue();
        assertThat(tasks.countAssignmentsOfStudent(anna, ALL_KINDS, ALL_STATUSES))
                .isEqualTo(3);
    }

    @Test
    void should_filterByKindAndStatus_when_requested() {
        tasks.save(teacherTask("От преподавателя", ux, 3, anna));
        tasks.save(new GroupTask(
                "Проект", null, teacher, ux, NOW.plus(Duration.ofDays(5)), List.of(anna, boris), null, null, NOW));
        PersonalTask done = tasks.save(personal("Сделано", anna, null));
        flushAndClear();
        finish(done.getId(), anna);

        assertThat(tasks.findAssignmentsOfStudent(anna, EnumSet.of(TaskKind.GROUP), ALL_STATUSES, 0, 10))
                .extracting(a -> a.getTask().getTitle())
                .containsExactly("Проект");
        assertThat(tasks.findAssignmentsOfStudent(anna, ALL_KINDS, EnumSet.of(TaskStatus.DONE), 0, 10))
                .extracting(a -> a.getTask().getTitle())
                .containsExactly("Сделано");
        assertThat(tasks.countAssignmentsOfStudent(
                        anna,
                        EnumSet.of(TaskKind.TEACHER, TaskKind.GROUP),
                        EnumSet.complementOf(EnumSet.of(TaskStatus.DONE))))
                .isEqualTo(2);
    }

    @Test
    void should_pageAssignments_when_moreThanPageSize() {
        for (int day = 1; day <= 3; day++) {
            tasks.save(personal("Задача " + day, anna, NOW.plus(Duration.ofDays(day))));
        }
        flushAndClear();

        assertThat(tasks.findAssignmentsOfStudent(anna, ALL_KINDS, ALL_STATUSES, 1, 2))
                .extracting(a -> a.getTask().getTitle())
                .containsExactly("Задача 3");
    }

    @Test
    void should_rejectEmptyFilter_when_noKindsOrStatusesGiven() {
        // The repository proxy translates IllegalArgumentException into Spring's DataAccessException hierarchy.
        assertThatThrownBy(() -> tasks.findAssignmentsOfStudent(anna, Set.of(), ALL_STATUSES, 0, 10))
                .isInstanceOf(InvalidDataAccessApiUsageException.class)
                .hasMessageContaining("filter must not be empty");
        assertThatThrownBy(() -> tasks.countAssignmentsOfStudent(anna, ALL_KINDS, Set.of()))
                .isInstanceOf(InvalidDataAccessApiUsageException.class);
    }

    @Test
    void should_returnAuthorsTasksNewestFirst_when_queryingByAuthor() {
        long first = tasks.save(teacherTask("Первая", ux, 3, anna)).getId();
        long second = tasks.save(teacherTask("Вторая", english, 3, boris)).getId();
        tasks.save(personal("Своя", anna, null));
        flushAndClear();

        assertThat(tasks.findByAuthor(teacher, 0, 10)).extracting(Task::getId).containsExactly(second, first);
        assertThat(tasks.countByAuthor(teacher)).isEqualTo(2);
        assertThat(tasks.findByAuthor(anna, 0, 10)).hasSize(1);
    }

    @Test
    void should_returnAllAssignmentsOfGivenTasks_when_askedInBatch() {
        long team = tasks.save(new GroupTask(
                        "Проект",
                        null,
                        teacher,
                        ux,
                        NOW.plus(Duration.ofDays(5)),
                        List.of(anna, boris),
                        null,
                        null,
                        NOW))
                .getId();
        long own = tasks.save(personal("Своя", boris, null)).getId();
        flushAndClear();

        assertThat(tasks.findAssignmentsOfTasks(List.of(team, own)))
                .extracting(a -> a.getTask().getId() + ":" + a.getStudentId())
                .containsExactly(team + ":" + anna, team + ":" + boris, own + ":" + boris);
        assertThat(tasks.findAssignmentsOfTasks(List.of())).isEmpty();
    }

    @Test
    void should_loadCourseTasksWithAssignments_when_grading() {
        long uxTask = tasks.save(teacherTask("UX", ux, 3, anna, boris)).getId();
        tasks.save(teacherTask("English", english, 3, anna));
        flushAndClear();

        List<Task> found = tasks.findByCourseWithAssignments(ux);

        assertThat(found).extracting(Task::getId).containsExactly(uxTask);
        assertThat(entityManager
                        .getEntityManagerFactory()
                        .getPersistenceUnitUtil()
                        .isLoaded(found.getFirst(), "assignments"))
                .isTrue();
        assertThat(found.getFirst().getAssignments()).hasSize(2);
    }

    @Test
    void should_writeHistory_when_eachTransitionSavedAndFlushed() {
        PersonalTask task = tasks.save(personal("Своя", anna, null));
        flushAndClear();

        finish(task.getId(), anna);

        assertThat(jdbc.sql("""
                        select count(*) from task_status_history h join task_assignments a on a.id = h.assignment_id
                        where a.task_id = :id""").param("id", task.getId()).query(Long.class).single())
                .isEqualTo(3);
    }

    @Test
    void should_removeTaskWithAssignments_when_deleted() {
        long id = tasks.save(teacherTask("Удалить", ux, 3, anna, boris)).getId();
        flushAndClear();

        tasks.delete(tasks.findById(id).orElseThrow());
        flushAndClear();

        assertThat(tasks.findById(id)).isEmpty();
        assertThat(tasks.findAssignmentsOfTasks(List.of(id))).isEmpty();
    }

    // --- helpers ----------------------------------------------------------------------------------------------------

    /** TODO -> IN_PROGRESS -> DONE of a personal task, one saveAndFlush per transition. */
    private void finish(long taskId, long studentId) {
        for (int step = 0; step < 2; step++) {
            Task task = tasks.findById(taskId).orElseThrow();
            task.findAssignment(studentId).orElseThrow().advance();
            tasks.saveAndFlush(task);
        }
        entityManager.clear();
    }

    private TeacherTask teacherTask(String title, long course, int days, Long... students) {
        return new TeacherTask(
                title,
                null,
                teacher,
                course,
                null,
                NOW.plus(Duration.ofDays(days)),
                List.of(students),
                null,
                null,
                NOW);
    }

    private static PersonalTask personal(String title, long student, Instant deadline) {
        return new PersonalTask(title, null, student, null, deadline, NOW);
    }

    private long course(long group, String subject) {
        long subjectId = jdbc.sql("insert into subjects (name) values (:name) returning id")
                .param("name", subject)
                .query(Long.class)
                .single();
        return id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subjectId, teacher));
    }

    private long student(String email, long group) {
        return id("""
                insert into users (role, email, password_hash, full_name, group_id)
                values ('STUDENT', '%s', 'x', 'Студент', %d) returning id""".formatted(email, group));
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
