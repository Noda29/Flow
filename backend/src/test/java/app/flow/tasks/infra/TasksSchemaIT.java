package app.flow.tasks.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.IntegrationTest;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Database-level guarantees of V5 for tasks and assignments, checked with plain SQL (bypassing Java). */
@IntegrationTest
@Transactional
class TasksSchemaIT {

    private static final OffsetDateTime DEADLINE = OffsetDateTime.parse("2026-05-30T18:00:00+06:00");

    private final JdbcClient jdbc;

    private long student;
    private long teacher;
    private long uxCourse;
    private long englishCourse;
    private long uxLab;

    @Autowired
    TasksSchemaIT(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        long ux = id("insert into subjects (name) values ('UX-UI') returning id");
        long english = id("insert into subjects (name) values ('Английский язык') returning id");
        long room = id("insert into rooms (code) values ('209') returning id");
        student = id("""
                insert into users (role, email, password_hash, full_name, group_id)
                values ('STUDENT', 's@flow.kg', 'x', 'Студент', %d) returning id""".formatted(group));
        teacher = id("""
                insert into users (role, email, password_hash, full_name, department)
                values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id""");
        uxCourse = id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, ux, teacher));
        englishCourse =
                id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                        .formatted(group, english, teacher));
        uxLab = id("""
                insert into lessons (lesson_type, course_offering_id, group_id, teacher_id, room_id, starts_at, ends_at)
                values ('LAB_WORK', %d, %d, %d, %d, '2026-05-20T10:00:00+06', '2026-05-20T12:00:00+06')
                returning id""".formatted(uxCourse, group, teacher, room));
    }

    @Test
    void should_acceptEveryKind_when_authorHasMatchingRole() {
        assertThatCode(() -> {
                    insertTask("PERSONAL", student, null, null, null);
                    insertTask("TEACHER", teacher, uxCourse, uxLab, DEADLINE);
                    insertTask("GROUP", teacher, uxCourse, null, DEADLINE);
                })
                .doesNotThrowAnyException();
    }

    @Test
    void should_rejectPersonalTask_when_authorIsTeacher() {
        assertRejected(() -> insertTask("PERSONAL", teacher, null, null, null), "fk_tasks_author");
    }

    @Test
    void should_rejectTeacherTask_when_authorIsStudent() {
        assertRejected(() -> insertTask("TEACHER", student, uxCourse, null, DEADLINE), "fk_tasks_author");
    }

    @Test
    void should_rejectTeacherTask_when_courseMissing() {
        assertRejected(() -> insertTask("TEACHER", teacher, null, null, DEADLINE), "chk_tasks_course_required");
    }

    @Test
    void should_rejectGroupTask_when_deadlineMissing() {
        assertRejected(() -> insertTask("GROUP", teacher, uxCourse, null, null), "chk_tasks_deadline_required");
    }

    @Test
    void should_rejectLesson_when_taskIsNotTeacherTask() {
        assertRejected(
                () -> insertTask("GROUP", teacher, uxCourse, uxLab, DEADLINE),
                "chk_tasks_lesson_only_for_teacher_task");
    }

    @Test
    void should_rejectLesson_when_lessonBelongsToAnotherCourse() {
        assertRejected(() -> insertTask("TEACHER", teacher, englishCourse, uxLab, DEADLINE), "fk_tasks_lesson");
    }

    @Test
    void should_rejectAssignment_when_userIsNotStudent() {
        long task = insertTask("TEACHER", teacher, uxCourse, null, DEADLINE);

        assertRejected(() -> assign(task, teacher), "fk_task_assignments_student");
    }

    @Test
    void should_rejectSecondAssignment_when_sameStudentAndTask() {
        long task = insertTask("TEACHER", teacher, uxCourse, null, DEADLINE);
        assign(task, student);

        assertRejected(() -> assign(task, student), "uq_task_assignments_task_student");
    }

    @Test
    void should_deleteAssignmentsAndHistory_when_taskDeleted() {
        long task = insertTask("PERSONAL", student, null, null, null);
        assign(task, student);

        jdbc.sql("delete from tasks where id = :id").param("id", task).update();

        assertThat(count("task_assignments")).isZero();
        assertThat(count("task_status_history")).isZero();
    }

    @Test
    void should_rejectLessonDeletion_when_teacherTaskGradesIt() {
        insertTask("TEACHER", teacher, uxCourse, uxLab, DEADLINE);

        assertRejected(
                () -> jdbc.sql("delete from lessons where id = :id")
                        .param("id", uxLab)
                        .update(),
                "fk_tasks_lesson");
    }

    // --- V6: grading -----------------------------------------------------------------------------------------------

    @Test
    void should_rejectGrading_when_personalTask() {
        long task = insertTask("PERSONAL", student, null, null, null);

        assertRejected(
                () -> jdbc.sql("update tasks set max_score = 10 where id = :id")
                        .param("id", task)
                        .update(),
                "chk_tasks_grading_only_for_reviewed");
    }

    @Test
    void should_rejectMissingWeight_when_reviewedTask() {
        long task = insertTask("TEACHER", teacher, uxCourse, null, DEADLINE);

        assertRejected(
                () -> jdbc.sql("update tasks set weight = null where id = :id")
                        .param("id", task)
                        .update(),
                "chk_tasks_grading_only_for_reviewed");
    }

    @Test
    void should_rejectScore_when_assignmentNotDone() {
        long task = insertTask("TEACHER", teacher, uxCourse, null, DEADLINE);
        assign(task, student);

        assertRejected(
                () -> jdbc.sql("update task_assignments set score = 5 where task_id = :id")
                        .param("id", task)
                        .update(),
                "chk_task_assignments_score_only_when_done");
    }

    @Test
    void should_requireNExactlyForBestN_when_storingPolicy() {
        assertRejected(
                () -> jdbc.sql("insert into course_grading_policies (course_offering_id, method) values (:c, 'BEST_N')")
                        .param("c", uxCourse)
                        .update(),
                "chk_course_grading_policies_best_n");
    }

    @Test
    void should_deletePolicy_when_courseDeleted() {
        jdbc.sql("insert into course_grading_policies (course_offering_id, method) values (:c, 'SIMPLE')")
                .param("c", englishCourse)
                .update();

        jdbc.sql("delete from course_offerings where id = :c")
                .param("c", englishCourse)
                .update();

        assertThat(count("course_grading_policies")).isZero();
    }

    // --- helpers ----------------------------------------------------------------------------------------------------

    private long insertTask(String kind, long author, Long course, Long lesson, OffsetDateTime deadline) {
        return jdbc.sql("""
                        insert into tasks (kind, title, author_id, course_offering_id, lesson_id, deadline, weight)
                        values (:kind, 'Задача', :author, :course, :lesson, :deadline, :weight) returning id""")
                .param("kind", kind)
                .param("author", author)
                .param("course", course)
                .param("lesson", lesson)
                .param("deadline", deadline)
                .param("weight", kind.equals("PERSONAL") ? null : BigDecimal.ONE)
                .query(Long.class)
                .single();
    }

    private void assign(long task, long user) {
        jdbc.sql("insert into task_assignments (task_id, student_id) values (:task, :user)")
                .param("task", task)
                .param("user", user)
                .update();
    }

    private static void assertRejected(Runnable statement, String constraint) {
        assertThatThrownBy(statement::run)
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining(constraint);
    }

    private long count(String table) {
        return jdbc.sql("select count(*) from " + table).query(Long.class).single();
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
