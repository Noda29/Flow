package app.flow.learning.infra;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import app.flow.IntegrationTest;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.Teacher;
import app.flow.identity.domain.UserRepository;
import app.flow.learning.domain.AttendanceRecord;
import app.flow.learning.domain.AttendanceRepository;
import app.flow.learning.domain.AttendanceStatus;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lecture;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.Room;
import app.flow.learning.domain.RoomRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.annotation.Transactional;

/** Mapping of {@link AttendanceRecord} and the V20 constraints that protect the table from code that skips Java. */
@IntegrationTest
@Transactional
class AttendanceRepositoryIT {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant FIRST_START = Instant.parse("2026-12-07T03:00:00Z");
    private static final Instant SECOND_START = Instant.parse("2026-12-08T03:00:00Z");
    private static final Instant FUTURE_START = Instant.parse("2026-12-14T03:00:00Z");

    private final AttendanceRepository attendance;
    private final LessonRepository lessons;
    private final CourseOfferingRepository courses;
    private final StudyGroupRepository groups;
    private final SubjectRepository subjects;
    private final RoomRepository rooms;
    private final UserRepository users;
    private final EntityManager entityManager;
    private final JdbcClient jdbc;

    private long teacher;
    private long student;
    private long otherStudent;
    private CourseOffering db;
    private CourseOffering oop;
    private Lesson first;
    private Lesson second;
    private Lesson oopLesson;

    @Autowired
    AttendanceRepositoryIT(
            AttendanceRepository attendance,
            LessonRepository lessons,
            CourseOfferingRepository courses,
            StudyGroupRepository groups,
            SubjectRepository subjects,
            RoomRepository rooms,
            UserRepository users,
            EntityManager entityManager,
            JdbcClient jdbc) {
        this.attendance = attendance;
        this.lessons = lessons;
        this.courses = courses;
        this.groups = groups;
        this.subjects = subjects;
        this.rooms = rooms;
        this.users = users;
        this.entityManager = entityManager;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        StudyGroup group = groups.save(new StudyGroup("D-23-2", NOW));
        teacher = users.save(new Teacher("t@flow.kg", "$2a$10$x", "Шамилова Аяна", "ИТ", NOW))
                .getId();
        student = users.save(new Student("s1@flow.kg", "$2a$10$x", "Студент 1", group.getId(), NOW))
                .getId();
        otherStudent = users.save(new Student("s2@flow.kg", "$2a$10$x", "Студент 2", group.getId(), NOW))
                .getId();
        Room room = rooms.save(new Room("101", 30, NOW));
        db = courses.save(new CourseOffering(group, subjects.save(new Subject("Базы данных", NOW)), teacher, NOW));
        oop = courses.save(new CourseOffering(group, subjects.save(new Subject("ООП", NOW)), teacher, NOW));
        first = lessons.saveAndFlush(lecture(db, room, FIRST_START));
        second = lessons.saveAndFlush(lecture(db, room, SECOND_START));
        oopLesson = lessons.saveAndFlush(lecture(oop, room, SECOND_START.plus(Duration.ofHours(2))));
        lessons.saveAndFlush(lecture(db, room, FUTURE_START));
    }

    @Test
    void should_findMarksOfLesson_when_saved() {
        attendance.saveAllAndFlush(List.of(
                mark(first, student, AttendanceStatus.PRESENT, null),
                mark(first, otherStudent, AttendanceStatus.LATE, "на 10 минут"),
                mark(second, student, AttendanceStatus.ABSENT, null)));
        entityManager.clear();

        assertThat(attendance.findByLessonId(first.getId()))
                .extracting(AttendanceRecord::getStudentId, AttendanceRecord::getStatus, AttendanceRecord::getNote)
                .containsExactlyInAnyOrder(
                        tuple(student, AttendanceStatus.PRESENT, null),
                        tuple(otherStudent, AttendanceStatus.LATE, "на 10 минут"));
    }

    @Test
    void should_returnStudentHistoryLatestFirstWithSubject_when_listedByStudent() {
        attendance.saveAllAndFlush(List.of(
                mark(first, student, AttendanceStatus.PRESENT, null),
                mark(oopLesson, student, AttendanceStatus.EXCUSED, "справка"),
                mark(second, student, AttendanceStatus.ABSENT, null),
                mark(second, otherStudent, AttendanceStatus.PRESENT, null)));
        entityManager.clear();

        List<AttendanceRecord> history = attendance.findByStudentId(student);

        assertThat(history)
                .extracting(r -> r.getLesson().getId())
                .containsExactly(oopLesson.getId(), second.getId(), first.getId());
        // Fetched in the same query: reading the subject after clear() needs no lazy loading.
        assertThat(history.get(0).getLesson().getCourse().getSubject().getName())
                .isEqualTo("ООП");
    }

    @Test
    void should_returnOnlyMarksOfCourse_when_listedByCourse() {
        attendance.saveAllAndFlush(List.of(
                mark(first, student, AttendanceStatus.PRESENT, null),
                mark(second, student, AttendanceStatus.ABSENT, null),
                mark(oopLesson, student, AttendanceStatus.PRESENT, null)));
        entityManager.clear();

        assertThat(attendance.findByCourseId(db.getId())).hasSize(2);
        assertThat(attendance.findByCourseId(oop.getId())).hasSize(1);
    }

    @Test
    void should_listOnlyStartedLessonsLatestFirst_when_lessonsOfCourseRequested() {
        assertThat(lessons.findStartedForCourse(db.getId(), NOW))
                .extracting(Lesson::getId)
                .containsExactly(second.getId(), first.getId());
    }

    @Test
    void should_updateSameRow_when_remarked() {
        AttendanceRecord saved = attendance
                .saveAllAndFlush(List.of(mark(first, student, AttendanceStatus.ABSENT, null)))
                .get(0);

        saved.remark(AttendanceStatus.EXCUSED, "справка", teacher, NOW);
        entityManager.flush();

        assertThat(count("select count(*) from attendance_records where lesson_id = " + first.getId()))
                .isEqualTo(1);
        assertThat(jdbc.sql("select status from attendance_records where id = :id")
                        .param("id", saved.getId())
                        .query(String.class)
                        .single())
                .isEqualTo("EXCUSED");
    }

    @Test
    void should_rejectSecondMark_when_sameLessonAndStudent() {
        insert(first.getId(), student, "PRESENT", teacher);

        assertThatThrownBy(() -> insert(first.getId(), student, "ABSENT", teacher))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("uq_attendance_records_lesson_student");
    }

    @Test
    void should_rejectMark_when_statusUnknown() {
        assertThatThrownBy(() -> insert(first.getId(), student, "SICK", teacher))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("chk_attendance_records_status");
    }

    @Test
    void should_rejectMark_when_userIsNotAStudent() {
        assertThatThrownBy(() -> insert(first.getId(), teacher, "PRESENT", teacher))
                .isInstanceOf(DataIntegrityViolationException.class)
                .hasMessageContaining("fk_attendance_records_student");
    }

    @Test
    void should_deleteMarks_when_lessonDeleted() {
        insert(first.getId(), student, "PRESENT", teacher);

        jdbc.sql("delete from lessons where id = :id")
                .param("id", first.getId())
                .update();

        assertThat(count("select count(*) from attendance_records")).isZero();
    }

    @Test
    void should_deleteMarks_when_studentDeleted() {
        insert(first.getId(), student, "PRESENT", teacher);
        insert(first.getId(), otherStudent, "ABSENT", teacher);

        jdbc.sql("delete from users where id = :id").param("id", student).update();

        assertThat(count("select count(*) from attendance_records")).isEqualTo(1);
    }

    @Test
    void should_refuseToDeleteMarker_when_markerHasMarks() {
        long substitute = users.save(new Teacher("t2@flow.kg", "$2a$10$x", "Замена", "ИТ", NOW))
                .getId();
        entityManager.flush();
        insert(first.getId(), student, "PRESENT", substitute);

        assertThatThrownBy(() -> jdbc.sql("delete from users where id = :id")
                        .param("id", substitute)
                        .update())
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void should_findMarksOfSeveralStudents_when_askedInOneQuery() {
        StudyGroup otherGroup = groups.save(new StudyGroup("D-24-1", NOW));
        long stranger = users.save(new Student("s3@flow.kg", "$2a$10$x", "Студент 3", otherGroup.getId(), NOW))
                .getId();
        attendance.saveAllAndFlush(List.of(
                mark(first, student, AttendanceStatus.PRESENT, null),
                mark(second, student, AttendanceStatus.ABSENT, null),
                mark(first, otherStudent, AttendanceStatus.LATE, null),
                mark(first, stranger, AttendanceStatus.ABSENT, null)));
        entityManager.clear();

        assertThat(attendance.findByStudentIdIn(List.of(student, otherStudent)))
                .extracting(AttendanceRecord::getStudentId, AttendanceRecord::getStatus)
                .containsExactlyInAnyOrder(
                        tuple(student, AttendanceStatus.PRESENT),
                        tuple(student, AttendanceStatus.ABSENT),
                        tuple(otherStudent, AttendanceStatus.LATE));
    }

    private AttendanceRecord mark(Lesson lesson, long studentId, AttendanceStatus status, String note) {
        return new AttendanceRecord(lesson, studentId, status, note, teacher, NOW);
    }

    private static Lecture lecture(CourseOffering course, Room room, Instant start) {
        return new Lecture(course, room, start, start.plus(Duration.ofMinutes(80)), null, NOW);
    }

    private void insert(long lessonId, long studentId, String status, long markedBy) {
        entityManager.flush();
        jdbc.sql("""
                        insert into attendance_records (lesson_id, student_id, status, marked_by)
                        values (:lesson, :student, :status, :markedBy)
                        """)
                .param("lesson", lessonId)
                .param("student", studentId)
                .param("status", status)
                .param("markedBy", markedBy)
                .update();
    }

    private long count(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
