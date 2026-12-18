package app.flow.identity.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.flow.IntegrationTest;
import app.flow.identity.domain.Admin;
import app.flow.identity.domain.Curator;
import app.flow.identity.domain.Role;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.Teacher;
import app.flow.identity.domain.User;
import app.flow.identity.domain.UserRepository;
import jakarta.persistence.EntityManager;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/**
 * Repository mapping against real PostgreSQL: inheritance round-trip, case-insensitive email, and the CHECK
 * constraints / trigger from V2. Each test runs in a transaction that is rolled back afterwards.
 */
@IntegrationTest
@Transactional
class UserRepositoryIT {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final String HASH = "$2a$10$abcdefghijklmnopqrstuv";

    private final UserRepository users;
    private final EntityManager entityManager;
    private final JdbcClient jdbc;

    private Long groupId;

    @Autowired
    UserRepositoryIT(UserRepository users, EntityManager entityManager, JdbcClient jdbc) {
        this.users = users;
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void createGroup() {
        groupId = jdbc.sql("insert into study_groups (code) values ('D-23-2') returning id")
                .query(Long.class)
                .single();
    }

    @Test
    void should_loadEachSubtypeAsItsOwnClass_when_savedAndReloaded() {
        Long studentId = users.save(new Student("s@flow.kg", HASH, "Студент", groupId, NOW))
                .getId();
        Long teacherId = users.save(new Teacher("t@flow.kg", HASH, "Преподаватель", "Кафедра ИТ", NOW))
                .getId();
        Long curatorId =
                users.save(new Curator("c@flow.kg", HASH, "Куратор", null, NOW)).getId();
        Long adminId = users.save(new Admin("a@flow.kg", HASH, "Админ", NOW)).getId();
        flushAndClear();

        assertThat(users.findById(studentId))
                .get()
                .isInstanceOfSatisfying(
                        Student.class, s -> assertThat(s.getGroupId()).isEqualTo(groupId));
        assertThat(users.findById(teacherId))
                .get()
                .isInstanceOfSatisfying(
                        Teacher.class, t -> assertThat(t.getDepartment()).isEqualTo("Кафедра ИТ"));
        assertThat(users.findById(curatorId))
                .get()
                .isInstanceOfSatisfying(
                        Curator.class, c -> assertThat(c.getDepartment()).isNull());
        assertThat(users.findById(adminId)).get().isInstanceOf(Admin.class);
    }

    @Test
    void should_storeRoleDiscriminator_when_saved() {
        Long id = users.save(new Teacher("t@flow.kg", HASH, "Преподаватель", "Кафедра ИТ", NOW))
                .getId();
        flushAndClear();

        String role = jdbc.sql("select role from users where id = :id")
                .param("id", id)
                .query(String.class)
                .single();

        assertThat(role).isEqualTo("TEACHER");
    }

    @Test
    void should_findUser_when_emailDiffersInCase() {
        users.save(new Admin("admin@flow.kg", HASH, "Админ", NOW));
        flushAndClear();

        assertThat(users.findByEmail("ADMIN@Flow.KG"))
                .get()
                .extracting(User::getEmail)
                .isEqualTo("admin@flow.kg");
        assertThat(users.findByEmail("other@flow.kg")).isEmpty();
    }

    @Test
    void should_reportExistence_when_emailDiffersInCase() {
        users.save(new Admin("admin@flow.kg", HASH, "Админ", NOW));
        flushAndClear();

        assertThat(users.existsByEmail("Admin@FLOW.kg")).isTrue();
        assertThat(users.existsByEmail("other@flow.kg")).isFalse();
    }

    @Test
    void should_reportAdminExists_when_adminSaved() {
        users.save(new Teacher("t@flow.kg", HASH, "Преподаватель", "Кафедра ИТ", NOW));
        users.save(new Admin("admin@flow.kg", HASH, "Админ", NOW));
        flushAndClear();

        assertThat(users.existsByRole(Role.ADMIN)).isTrue();
        assertThat(users.existsByRole(Role.TEACHER)).isTrue();
    }

    // The checks below bypass Java invariants on purpose: they prove the database protects itself.

    @Test
    void should_rejectInsert_when_emailDuplicatesIgnoringCase() {
        insertUser("ADMIN", "admin@flow.kg", null, null);

        assertThatThrownBy(() -> insertUser("ADMIN", "ADMIN@flow.kg", null, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("ux_users_email_lower");
    }

    @Test
    void should_rejectInsert_when_studentHasNoGroup() {
        assertThatThrownBy(() -> insertUser("STUDENT", "s@flow.kg", null, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_users_student_group");
    }

    @Test
    void should_rejectInsert_when_nonStudentHasGroup() {
        assertThatThrownBy(() -> insertUser("ADMIN", "a@flow.kg", groupId, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_users_student_group");
    }

    @Test
    void should_rejectInsert_when_teacherHasNoDepartment() {
        assertThatThrownBy(() -> insertUser("TEACHER", "t@flow.kg", null, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_users_teacher_department");
    }

    @Test
    void should_rejectInsert_when_adminHasDepartment() {
        assertThatThrownBy(() -> insertUser("ADMIN", "a@flow.kg", null, "Кафедра ИТ"))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_users_department_owner");
    }

    @Test
    void should_rejectInsert_when_roleIsUnknown() {
        assertThatThrownBy(() -> insertUser("GUEST", "g@flow.kg", null, null))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_users_role");
    }

    @Test
    void should_rejectGroupDeletion_when_groupHasStudents() {
        insertUser("STUDENT", "s@flow.kg", groupId, null);

        assertThatThrownBy(() -> jdbc.sql("delete from study_groups where id = :id")
                        .param("id", groupId)
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void should_returnOnlyStudentsOfGroup_when_listingStudentIds() {
        insertUser("STUDENT", "s1@flow.kg", groupId, null);
        insertUser("STUDENT", "s2@flow.kg", groupId, null);
        insertUser("TEACHER", "t@flow.kg", null, "ИТ");

        List<Long> ids = users.findStudentIdsOfGroup(groupId);

        assertThat(ids).hasSize(2).isSorted();
        assertThat(users.findStudentIdsOfGroup(-1L)).isEmpty();
    }

    @Test
    void should_loadStudentsOfMultipleGroupsInOneQuery_when_batchRequested() {
        Long secondGroup = jdbc.sql("insert into study_groups (code) values ('D-23-3') returning id")
                .query(Long.class)
                .single();
        Long otherGroup = jdbc.sql("insert into study_groups (code) values ('D-23-4') returning id")
                .query(Long.class)
                .single();
        insertUser("STUDENT", "g1@flow.kg", groupId, null);
        insertUser("STUDENT", "g2@flow.kg", secondGroup, null);
        insertUser("STUDENT", "other@flow.kg", otherGroup, null);
        insertUser("TEACHER", "t2@flow.kg", null, "ИТ");

        List<Student> found = users.findStudentsByGroupIdIn(List.of(groupId, secondGroup));

        assertThat(found).extracting(Student::getEmail).containsExactly("g1@flow.kg", "g2@flow.kg");
    }

    @Test
    void should_refreshUpdatedAt_when_rowUpdated() {
        OffsetDateTime past = OffsetDateTime.parse("2020-01-01T00:00:00Z");
        Long id = jdbc.sql("""
                        insert into users (role, email, password_hash, full_name, created_at, updated_at)
                        values ('ADMIN', 'a@flow.kg', :hash, 'Админ', :past, :past)
                        returning id
                        """)
                .param("hash", HASH)
                .param("past", past)
                .query(Long.class)
                .single();

        jdbc.sql("update users set full_name = 'Новое имя' where id = :id")
                .param("id", id)
                .update();

        OffsetDateTime updatedAt = jdbc.sql("select updated_at from users where id = :id")
                .param("id", id)
                .query(OffsetDateTime.class)
                .single();
        assertThat(updatedAt).isAfter(past.plus(1, ChronoUnit.DAYS));
    }

    private void insertUser(String role, String email, Long group, String department) {
        jdbc.sql("""
                        insert into users (role, email, password_hash, full_name, group_id, department)
                        values (:role, :email, :hash, 'Тест', :groupId, :department)
                        """)
                .param("role", role)
                .param("email", email)
                .param("hash", HASH)
                .param("groupId", group)
                .param("department", department)
                .update();
    }

    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
