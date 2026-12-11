package app.flow.learning.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.IntegrationTest;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/**
 * Database-level guarantees of V3, checked with plain SQL (bypassing Java): EXCLUDE constraints, the composite FK
 * that keeps lessons.group_id/teacher_id in sync with the course, and role-checked user references.
 */
@IntegrationTest
@Transactional
class LearningSchemaIT {

    private static final OffsetDateTime DAY = OffsetDateTime.parse("2026-05-20T00:00:00+06:00");

    private final JdbcClient jdbc;

    private long groupA;
    private long groupB;
    private long teacher1;
    private long teacher2;
    private long curator;
    private long room209;
    private long room107;
    private long typographyForA; // group A, teacher 1
    private long uxForB; // group B, teacher 2
    private long englishForA; // group A, teacher 2

    @Autowired
    LearningSchemaIT(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        groupA = insertReturningId("insert into study_groups (code) values ('D-23-1') returning id");
        groupB = insertReturningId("insert into study_groups (code) values ('D-23-2') returning id");
        teacher1 = insertUser("TEACHER", "t1@flow.kg", "Кафедра дизайна");
        teacher2 = insertUser("TEACHER", "t2@flow.kg", "Кафедра языков");
        curator = insertUser("CURATOR", "c@flow.kg", null);
        room209 = insertReturningId("insert into rooms (code, capacity) values ('209', 30) returning id");
        room107 = insertReturningId("insert into rooms (code) values ('107') returning id");
        long typography = insertReturningId("insert into subjects (name) values ('Типографика') returning id");
        long ux = insertReturningId("insert into subjects (name) values ('UX-UI') returning id");
        long english = insertReturningId("insert into subjects (name) values ('Английский язык') returning id");
        typographyForA = insertOffering(groupA, typography, teacher1);
        uxForB = insertOffering(groupB, ux, teacher2);
        englishForA = insertOffering(groupA, english, teacher2);
    }

    // --- EXCLUDE: nobody and nothing in two places at once ---------------------------------------------------------

    @Test
    void should_rejectLesson_when_roomAlreadyBusy() {
        insertLesson("LECTURE", typographyForA, room209, at(10, 0), at(11, 30));

        assertThatThrownBy(() -> insertLesson("PRACTICE", uxForB, room209, at(11, 0), at(12, 0)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ex_lessons_room_overlap");
    }

    @Test
    void should_acceptLesson_when_itStartsExactlyWhenPreviousEnds() {
        insertLesson("LECTURE", typographyForA, room209, at(10, 0), at(11, 30));

        assertThatCode(() -> insertLesson("PRACTICE", uxForB, room209, at(11, 30), at(12, 30)))
                .doesNotThrowAnyException();
    }

    @Test
    void should_rejectLesson_when_groupAlreadyInAnotherRoom() {
        insertLesson("LECTURE", typographyForA, room209, at(13, 0), at(13, 30));

        // Same group A, different subject, teacher and room: the mock-up bug ("История дизайна" twice at 13:00).
        assertThatThrownBy(() -> insertLesson("PRACTICE", englishForA, room107, at(13, 0), at(13, 30)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ex_lessons_group_overlap");
    }

    @Test
    void should_rejectLesson_when_teacherAlreadyTeachingElsewhere() {
        insertLesson("PRACTICE", uxForB, room209, at(10, 0), at(11, 0));

        // Teacher 2 also teaches English to group A, in another room, at an overlapping time.
        assertThatThrownBy(() -> insertLesson("PRACTICE", englishForA, room107, at(10, 30), at(11, 30)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ex_lessons_teacher_overlap");
    }

    // --- Composite FK keeps the copied group/teacher equal to the course ------------------------------------------

    @Test
    void should_rejectLesson_when_groupCopyDiffersFromCourse() {
        assertThatThrownBy(() -> jdbc.sql("""
                                insert into lessons (lesson_type, course_offering_id, group_id, teacher_id, room_id,
                                                     starts_at, ends_at)
                                values ('LECTURE', :offering, :wrongGroup, :teacher, :room, :start, :end)
                                """)
                        .param("offering", typographyForA)
                        .param("wrongGroup", groupB)
                        .param("teacher", teacher1)
                        .param("room", room209)
                        .param("start", at(10, 0))
                        .param("end", at(11, 0))
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_lessons_course_offering");
    }

    @Test
    void should_updateLessonTeacher_when_courseTeacherChanges() {
        long lesson = insertLesson("LECTURE", typographyForA, room209, at(10, 0), at(11, 0));

        jdbc.sql("update course_offerings set teacher_id = :t where id = :id")
                .param("t", teacher2)
                .param("id", typographyForA)
                .update();

        Long teacherInLesson = jdbc.sql("select teacher_id from lessons where id = :id")
                .param("id", lesson)
                .query(Long.class)
                .single();
        assertThat(teacherInLesson).isEqualTo(teacher2);
    }

    @Test
    void should_rejectCourseDeletion_when_courseHasLessons() {
        insertLesson("LECTURE", typographyForA, room209, at(10, 0), at(11, 0));

        assertThatThrownBy(() -> jdbc.sql("delete from course_offerings where id = :id")
                        .param("id", typographyForA)
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_lessons_course_offering");
        // No re-count here: after an error PostgreSQL aborts the test transaction; a failed statement deletes nothing.
    }

    // --- Role-checked references ------------------------------------------------------------------------------------

    @Test
    void should_rejectCourse_when_teacherIsNotATeacher() {
        long subject = insertReturningId("insert into subjects (name) values ('История дизайна') returning id");

        assertThatThrownBy(() -> insertOffering(groupB, subject, curator))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_course_offerings_teacher");
    }

    @Test
    void should_rejectCurator_when_userIsNotACurator() {
        assertThatThrownBy(() -> setCurator(groupA, teacher1))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_study_groups_curator");
    }

    @Test
    void should_clearCurator_when_curatorUserDeleted() {
        setCurator(groupA, curator);

        jdbc.sql("delete from users where id = :id").param("id", curator).update();

        Long curatorId = jdbc.sql("select curator_id from study_groups where id = :id")
                .param("id", groupA)
                .query(Long.class)
                .optional()
                .orElse(null);
        assertThat(curatorId).isNull();
    }

    // --- Plain CHECKs -----------------------------------------------------------------------------------------------

    @Test
    void should_rejectLesson_when_endIsNotAfterStart() {
        assertThatThrownBy(() -> insertLesson("LECTURE", typographyForA, room209, at(11, 0), at(11, 0)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_lessons_time_order");
    }

    @Test
    void should_rejectLesson_when_typeUnknown() {
        assertThatThrownBy(() -> insertLesson("SEMINAR", typographyForA, room209, at(10, 0), at(11, 0)))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_lessons_type");
    }

    @Test
    void should_rejectCourse_when_groupAlreadyStudiesSubject() {
        long typography = jdbc.sql("select subject_id from course_offerings where id = :id")
                .param("id", typographyForA)
                .query(Long.class)
                .single();

        assertThatThrownBy(() -> insertOffering(groupA, typography, teacher2))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_course_offerings_group_subject");
    }

    // --- helpers ----------------------------------------------------------------------------------------------------

    /** Inserts a lesson copying group/teacher from its course, as the application will do. */
    private long insertLesson(String type, long offering, long room, OffsetDateTime start, OffsetDateTime end) {
        return jdbc.sql("""
                        insert into lessons (lesson_type, course_offering_id, group_id, teacher_id, room_id,
                                             starts_at, ends_at)
                        select :type, co.id, co.group_id, co.teacher_id, :room, :start, :end
                        from course_offerings co
                        where co.id = :offering
                        returning id
                        """)
                .param("type", type)
                .param("offering", offering)
                .param("room", room)
                .param("start", start)
                .param("end", end)
                .query(Long.class)
                .single();
    }

    private long insertOffering(long group, long subject, long teacher) {
        return jdbc.sql("""
                        insert into course_offerings (group_id, subject_id, teacher_id)
                        values (:group, :subject, :teacher)
                        returning id
                        """)
                .param("group", group)
                .param("subject", subject)
                .param("teacher", teacher)
                .query(Long.class)
                .single();
    }

    private long insertUser(String role, String email, String department) {
        return jdbc.sql("""
                        insert into users (role, email, password_hash, full_name, department)
                        values (:role, :email, '$2a$10$x', 'Тест', :department)
                        returning id
                        """)
                .param("role", role)
                .param("email", email)
                .param("department", department)
                .query(Long.class)
                .single();
    }

    private void setCurator(long group, long user) {
        jdbc.sql("update study_groups set curator_id = :user where id = :group")
                .param("user", user)
                .param("group", group)
                .update();
    }

    private long insertReturningId(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }

    private long countLessons() {
        return jdbc.sql("select count(*) from lessons").query(Long.class).single();
    }

    private static OffsetDateTime at(int hour, int minute) {
        return DAY.withHour(hour).withMinute(minute);
    }
}
