package app.flow.tasks.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.IntegrationTest;
import app.flow.tasks.domain.GroupTask;
import app.flow.tasks.domain.PersonalTask;
import app.flow.tasks.domain.Task;
import app.flow.tasks.domain.TaskAssignment;
import app.flow.tasks.domain.TaskStatus;
import app.flow.tasks.domain.TeacherTask;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceException;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** JPA mapping of the Task hierarchy against the real V5 schema: discriminator, cascade and the status trigger. */
@IntegrationTest
@Transactional
class TaskMappingIT {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant DEADLINE = NOW.plus(Duration.ofDays(7));

    private final EntityManager entityManager;
    private final JdbcClient jdbc;

    private long student1;
    private long student2;
    private long teacher;
    private long course;
    private long lab;

    @Autowired
    TaskMappingIT(EntityManager entityManager, JdbcClient jdbc) {
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        long subject = id("insert into subjects (name) values ('UX-UI') returning id");
        long room = id("insert into rooms (code) values ('209') returning id");
        student1 = student("s1@flow.kg", group);
        student2 = student("s2@flow.kg", group);
        teacher = id("""
                insert into users (role, email, password_hash, full_name, department)
                values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id""");
        course = id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subject, teacher));
        lab = id("""
                insert into lessons (lesson_type, course_offering_id, group_id, teacher_id, room_id, starts_at, ends_at)
                values ('LAB_WORK', %d, %d, %d, %d, '2026-05-20T10:00:00+06', '2026-05-20T12:00:00+06')
                returning id""".formatted(course, group, teacher, room));
    }

    @Test
    void should_loadEachSubtypeWithAssignments_when_savedAndReloaded() {
        long personal = persist(new PersonalTask("Своё", null, student1, null, null, NOW));
        long teacherTask = persist(new TeacherTask(
                "Лаба", "Описание", teacher, course, lab, DEADLINE, List.of(student1, student2), null, null, NOW));
        long groupTask = persist(
                new GroupTask("Проект", null, teacher, course, DEADLINE, List.of(student1, student2), null, null, NOW));
        flushAndClear();

        assertThat(entityManager.find(Task.class, personal)).isInstanceOf(PersonalTask.class);
        Task reloadedTeacherTask = entityManager.find(Task.class, teacherTask);
        assertThat(reloadedTeacherTask)
                .isInstanceOfSatisfying(
                        TeacherTask.class, t -> assertThat(t.getLessonId()).isEqualTo(lab));
        assertThat(reloadedTeacherTask.getAssignments())
                .extracting(TaskAssignment::getStudentId)
                .containsExactly(student1, student2);
        assertThat(entityManager.find(Task.class, groupTask)).isInstanceOf(GroupTask.class);
        assertThat(kindOf(groupTask)).isEqualTo("GROUP");
    }

    @Test
    void should_storeStatusAndHistory_when_assignmentAdvancedThroughJpa() {
        long taskId = persist(
                new TeacherTask("Эссе", null, teacher, course, null, DEADLINE, List.of(student1), null, null, NOW));
        flushAndClear();

        TaskAssignment assignment =
                entityManager.find(Task.class, taskId).getAssignments().getFirst();
        assignment.advance();
        entityManager.flush(); // one transition = one UPDATE, see the test below
        assignment.advance();
        flushAndClear();

        assertThat(jdbc.sql("select status from task_assignments where id = :id")
                        .param("id", assignment.getId())
                        .query(String.class)
                        .single())
                .isEqualTo(TaskStatus.SUBMITTED.name());
        assertThat(jdbc.sql("select count(*) from task_status_history where assignment_id = :id")
                        .param("id", assignment.getId())
                        .query(Long.class)
                        .single())
                .isEqualTo(3L);
    }

    @Test
    void should_rejectAtFlush_when_twoTransitionsCollapseIntoOneUpdate() {
        long taskId = persist(
                new TeacherTask("Эссе", null, teacher, course, null, DEADLINE, List.of(student1), null, null, NOW));
        flushAndClear();
        TaskAssignment assignment =
                entityManager.find(Task.class, taskId).getAssignments().getFirst();

        assignment.advance(); // TODO -> IN_PROGRESS, only in memory
        assignment.advance(); // IN_PROGRESS -> SUBMITTED, Hibernate will write just TODO -> SUBMITTED

        assertThatThrownBy(entityManager::flush)
                .isInstanceOf(PersistenceException.class)
                .hasMessageContaining("illegal task status transition TODO -> SUBMITTED");
    }

    @Test
    void should_storeGradingFieldsAndScore_when_savedThroughJpa() {
        long taskId = persist(new TeacherTask(
                "Экзамен",
                null,
                teacher,
                course,
                null,
                DEADLINE,
                List.of(student1),
                new BigDecimal("40"),
                new BigDecimal("3"),
                NOW));
        flushAndClear();
        for (int step = 0; step < 3; step++) {
            TaskAssignment a =
                    entityManager.find(Task.class, taskId).getAssignments().getFirst();
            if (step < 2) {
                a.advanceByStudent();
            } else {
                a.accept();
                a.grade(new BigDecimal("31.5"));
            }
            flushAndClear();
        }

        TeacherTask reloaded = (TeacherTask) entityManager.find(Task.class, taskId);
        assertThat(reloaded.getMaxScore()).isEqualByComparingTo("40");
        assertThat(reloaded.getWeight()).isEqualByComparingTo("3");
        assertThat(reloaded.getAssignments().getFirst().getScore()).isEqualByComparingTo("31.5");
    }

    @Test
    void should_deleteAssignments_when_taskRemoved() {
        long taskId = persist(
                new GroupTask("Проект", null, teacher, course, DEADLINE, List.of(student1, student2), null, null, NOW));
        flushAndClear();

        entityManager.remove(entityManager.find(Task.class, taskId));
        flushAndClear();

        assertThat(jdbc.sql("select count(*) from task_assignments")
                        .query(Long.class)
                        .single())
                .isZero();
    }

    private long persist(Task task) {
        entityManager.persist(task);
        return task.getId();
    }

    private String kindOf(long taskId) {
        return jdbc.sql("select kind from tasks where id = :id")
                .param("id", taskId)
                .query(String.class)
                .single();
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
