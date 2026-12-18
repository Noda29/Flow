package app.flow.learning.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import app.flow.identity.domain.Admin;
import app.flow.identity.domain.Curator;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.Teacher;
import app.flow.identity.domain.UserRepository;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lecture;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.Practice;
import app.flow.learning.domain.Room;
import app.flow.learning.domain.RoomRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Role matrix of the attendance API. Course "Базы данных" is taught by teacher1 to group A (students "Асанова" and
 * "Борисов", curated by curatorA); group B with its student, teacher2 and curatorB are outsiders. Two lessons of the
 * course are in the past, one far in the future.
 */
@IntegrationTest
@Transactional
class AttendanceApiIT {

    private static final Instant NOW = Instant.parse("2026-05-01T09:00:00Z");
    private static final Instant FIRST = Instant.parse("2026-05-20T04:00:00Z");
    private static final Instant SECOND = Instant.parse("2026-05-21T04:00:00Z");
    private static final Instant FUTURE = Instant.parse("2030-05-20T04:00:00Z");

    private final MockMvc mvc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final UserRepository users;
    private final StudyGroupRepository groups;
    private final SubjectRepository subjects;
    private final RoomRepository rooms;
    private final CourseOfferingRepository courses;
    private final LessonRepository lessons;
    private final JdbcClient jdbc;

    private long asanova;
    private long borisov;
    private long studentB;
    private long teacher1;
    private long teacher2;
    private long curatorA;
    private long curatorB;
    private long admin;
    private CourseOffering db;
    private Lesson first;
    private Lesson second;
    private Lesson future;

    @Autowired
    AttendanceApiIT(
            MockMvc mvc,
            JwtEncoder encoder,
            JwtProperties properties,
            UserRepository users,
            StudyGroupRepository groups,
            SubjectRepository subjects,
            RoomRepository rooms,
            CourseOfferingRepository courses,
            LessonRepository lessons,
            JdbcClient jdbc) {
        this.mvc = mvc;
        this.encoder = encoder;
        this.properties = properties;
        this.users = users;
        this.groups = groups;
        this.subjects = subjects;
        this.rooms = rooms;
        this.courses = courses;
        this.lessons = lessons;
        this.jdbc = jdbc;
    }

    @BeforeEach
    void seed() {
        StudyGroup groupA = groups.save(new StudyGroup("D-23-2", NOW));
        StudyGroup groupB = groups.save(new StudyGroup("D-23-1", NOW));
        teacher1 = users.save(new Teacher("t1@flow.kg", "$2a$10$x", "Шамилова Аяна", "ИТ", NOW))
                .getId();
        teacher2 = users.save(new Teacher("t2@flow.kg", "$2a$10$x", "Данияров Азамат", "ИТ", NOW))
                .getId();
        borisov = users.save(new Student("sb@flow.kg", "$2a$10$x", "Борисов Иван", groupA.getId(), NOW))
                .getId();
        asanova = users.save(new Student("sa@flow.kg", "$2a$10$x", "Асанова Айгерим", groupA.getId(), NOW))
                .getId();
        studentB = users.save(new Student("so@flow.kg", "$2a$10$x", "Студент Б", groupB.getId(), NOW))
                .getId();
        curatorA = users.save(new Curator("ca@flow.kg", "$2a$10$x", "Куратор А", null, NOW))
                .getId();
        curatorB = users.save(new Curator("cb@flow.kg", "$2a$10$x", "Куратор Б", null, NOW))
                .getId();
        admin = users.save(new Admin("a@flow.kg", "$2a$10$x", "Админ", NOW)).getId();
        groupA.assignCurator(curatorA);
        groupB.assignCurator(curatorB);

        Room room = rooms.save(new Room("101", 30, NOW));
        db = courses.save(new CourseOffering(groupA, subjects.save(new Subject("Базы данных", NOW)), teacher1, NOW));
        courses.save(new CourseOffering(groupB, subjects.save(new Subject("UX-UI", NOW)), teacher2, NOW));
        first = lessons.saveAndFlush(new Lecture(db, room, FIRST, FIRST.plus(Duration.ofMinutes(80)), "Ключи", NOW));
        second = lessons.saveAndFlush(
                new Practice(db, room, SECOND, SECOND.plus(Duration.ofMinutes(80)), "Нормализация", NOW));
        future = lessons.saveAndFlush(new Lecture(db, room, FUTURE, FUTURE.plus(Duration.ofMinutes(80)), null, NOW));
    }

    // --- GET /lessons/{id}/attendance: the whole group, staff only -------------------------------------------------

    @Test
    void should_listWholeGroupUnmarked_when_teacherOfCourse() throws Exception {
        sheet(teacher1, "TEACHER", first)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessonId").value(first.getId()))
                .andExpect(jsonPath("$.subjectName").value("Базы данных"))
                .andExpect(jsonPath("$.groupCode").value("D-23-2"))
                .andExpect(jsonPath("$.type").value("LECTURE"))
                .andExpect(jsonPath("$.topic").value("Ключи"))
                .andExpect(jsonPath("$.students[*].fullName", contains("Асанова Айгерим", "Борисов Иван")))
                .andExpect(jsonPath("$.students[0].status").value(nullValue()));
    }

    @Test
    void should_listSheet_when_curatorOfGroupOrAdmin() throws Exception {
        sheet(curatorA, "CURATOR", first).andExpect(status().isOk()).andExpect(jsonPath("$.students", hasSize(2)));
        sheet(admin, "ADMIN", first).andExpect(status().isOk()).andExpect(jsonPath("$.students", hasSize(2)));
    }

    @Test
    void should_return403OnSheet_when_studentOrOutsider() throws Exception {
        sheet(asanova, "STUDENT", first).andExpect(status().isForbidden());
        sheet(studentB, "STUDENT", first).andExpect(status().isForbidden());
        sheet(teacher2, "TEACHER", first).andExpect(status().isForbidden());
        sheet(curatorB, "CURATOR", first).andExpect(status().isForbidden());
    }

    @Test
    void should_return404OnSheet_when_lessonUnknown() throws Exception {
        mvc.perform(get("/api/lessons/{id}/attendance", Long.MAX_VALUE)
                        .header("Authorization", bearer(teacher1, "TEACHER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void should_return401_when_noToken() throws Exception {
        mvc.perform(get("/api/lessons/{id}/attendance", first.getId())).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/attendance/my")).andExpect(status().isUnauthorized());
    }

    // --- PUT /lessons/{id}/attendance: only the teacher of the course ----------------------------------------------

    @Test
    void should_markAndReturnSheet_when_teacherOfCourse() throws Exception {
        mark(teacher1, "TEACHER", first, marks(asanova, "PRESENT", null, borisov, "LATE", "на 10 минут"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[*].status", contains("PRESENT", "LATE")))
                .andExpect(jsonPath("$.students[1].note").value("на 10 минут"));

        sheet(curatorA, "CURATOR", first).andExpect(jsonPath("$.students[*].status", contains("PRESENT", "LATE")));
    }

    @Test
    void should_keepOneRowAndSameAnswer_when_sameMarksSentTwice() throws Exception {
        String body = marks(asanova, "PRESENT", null, borisov, "ABSENT", null);

        MvcResult once = mark(teacher1, "TEACHER", first, body)
                .andExpect(status().isOk())
                .andReturn();
        MvcResult twice = mark(teacher1, "TEACHER", first, body)
                .andExpect(status().isOk())
                .andReturn();

        assertThat(twice.getResponse().getContentAsString())
                .isEqualTo(once.getResponse().getContentAsString());
        assertThat(rowsOf(first)).isEqualTo(2);
    }

    @Test
    void should_updateExistingMark_when_markedAgainWithOtherStatus() throws Exception {
        mark(teacher1, "TEACHER", first, marks(borisov, "ABSENT", null)).andExpect(status().isOk());

        mark(teacher1, "TEACHER", first, marks(borisov, "EXCUSED", "справка"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.students[1].status").value("EXCUSED"))
                .andExpect(jsonPath("$.students[1].note").value("справка"));
        assertThat(rowsOf(first)).isEqualTo(1);
    }

    @Test
    void should_return403OnMark_when_notTeacherOfCourse() throws Exception {
        String body = marks(asanova, "PRESENT", null);
        mark(asanova, "STUDENT", first, body).andExpect(status().isForbidden());
        mark(teacher2, "TEACHER", first, body).andExpect(status().isForbidden());
        mark(curatorA, "CURATOR", first, body).andExpect(status().isForbidden());
        mark(admin, "ADMIN", first, body).andExpect(status().isForbidden());
        assertThat(rowsOf(first)).isZero();
    }

    @Test
    void should_return400_when_studentFromAnotherGroup() throws Exception {
        mark(teacher1, "TEACHER", first, marks(studentB, "PRESENT", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Студент " + studentB + " не учится в группе этого занятия"));
    }

    @Test
    void should_return400_when_lessonNotStartedYet() throws Exception {
        mark(teacher1, "TEACHER", future, marks(asanova, "PRESENT", null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail")
                        .value("Занятие ещё не началось: посещаемость отмечается после его начала"));
    }

    @Test
    void should_return400_when_bodyInvalid() throws Exception {
        mark(teacher1, "TEACHER", first, "{\"marks\":[{\"studentId\":" + asanova + "}]}")
                .andExpect(status().isBadRequest());
        mark(teacher1, "TEACHER", first, "{}").andExpect(status().isBadRequest());
        mark(teacher1, "TEACHER", first, marks(asanova, "SICK", null)).andExpect(status().isBadRequest());
    }

    @Test
    void should_return404OnMark_when_lessonUnknown() throws Exception {
        mvc.perform(put("/api/lessons/{id}/attendance", Long.MAX_VALUE)
                        .header("Authorization", bearer(teacher1, "TEACHER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(marks(asanova, "PRESENT", null)))
                .andExpect(status().isNotFound());
    }

    // --- GET /courses/{id}/attendance --------------------------------------------------------------------------------

    @Test
    void should_summariseStudentsAndListHeldLessons_when_courseSheetRequested() throws Exception {
        mark(teacher1, "TEACHER", first, marks(asanova, "PRESENT", null, borisov, "ABSENT", null));
        mark(teacher1, "TEACHER", second, marks(asanova, "LATE", null, borisov, "PRESENT", null));

        course(teacher1, "TEACHER")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.subjectName").value("Базы данных"))
                .andExpect(jsonPath(
                        "$.lessons[*].lessonId",
                        contains(second.getId().intValue(), first.getId().intValue())))
                .andExpect(jsonPath("$.lessons[0].markedCount").value(2))
                .andExpect(jsonPath("$.students[0].fullName").value("Асанова Айгерим"))
                .andExpect(jsonPath("$.students[0].summary.percent").value(100))
                .andExpect(jsonPath("$.students[0].summary.late").value(1))
                .andExpect(jsonPath("$.students[1].summary.percent").value(50))
                .andExpect(jsonPath("$.students[1].summary.absent").value(1));
    }

    @Test
    void should_allowCourseSheetOnlyToStaffOfCourse() throws Exception {
        course(curatorA, "CURATOR").andExpect(status().isOk());
        course(admin, "ADMIN").andExpect(status().isOk());
        course(asanova, "STUDENT").andExpect(status().isForbidden());
        course(teacher2, "TEACHER").andExpect(status().isForbidden());
        course(curatorB, "CURATOR").andExpect(status().isForbidden());
        mvc.perform(get("/api/courses/{id}/attendance", Long.MAX_VALUE)
                        .header("Authorization", bearer(teacher1, "TEACHER")))
                .andExpect(status().isNotFound());
    }

    // --- GET /attendance/my
    // -------------------------------------------------------------------------------------------

    @Test
    void should_returnOwnSummaryAndHistory_when_student() throws Exception {
        mark(teacher1, "TEACHER", first, marks(borisov, "ABSENT", null));
        mark(teacher1, "TEACHER", second, marks(borisov, "LATE", "автобус", asanova, "PRESENT", null));

        my(borisov, "STUDENT")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overall.total").value(2))
                .andExpect(jsonPath("$.overall.percent").value(50))
                .andExpect(jsonPath("$.courses", hasSize(1)))
                .andExpect(jsonPath("$.courses[0].subjectName").value("Базы данных"))
                .andExpect(jsonPath("$.courses[0].teacherName").value("Шамилова Аяна"))
                .andExpect(jsonPath("$.courses[0].summary.percent").value(50))
                .andExpect(jsonPath(
                        "$.history[*].lessonId",
                        contains(second.getId().intValue(), first.getId().intValue())))
                .andExpect(jsonPath("$.history[0].status").value("LATE"))
                .andExpect(jsonPath("$.history[0].note").value("автобус"))
                .andExpect(jsonPath("$.history[0].type").value("PRACTICE"));
    }

    @Test
    void should_showCoursesWithoutPercent_when_studentHasNoMarks() throws Exception {
        my(studentB, "STUDENT")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.overall.total").value(0))
                .andExpect(jsonPath("$.overall.percent").value(nullValue()))
                .andExpect(jsonPath("$.courses[0].subjectName").value("UX-UI"))
                .andExpect(jsonPath("$.history", hasSize(0)));
    }

    @Test
    void should_return403OnMy_when_notStudent() throws Exception {
        my(teacher1, "TEACHER").andExpect(status().isForbidden());
        my(curatorA, "CURATOR").andExpect(status().isForbidden());
        my(admin, "ADMIN").andExpect(status().isForbidden());
    }

    private ResultActions sheet(long userId, String role, Lesson lesson) throws Exception {
        return mvc.perform(
                get("/api/lessons/{id}/attendance", lesson.getId()).header("Authorization", bearer(userId, role)));
    }

    private ResultActions mark(long userId, String role, Lesson lesson, String json) throws Exception {
        return mvc.perform(put("/api/lessons/{id}/attendance", lesson.getId())
                .header("Authorization", bearer(userId, role))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private ResultActions course(long userId, String role) throws Exception {
        return mvc.perform(
                get("/api/courses/{id}/attendance", db.getId()).header("Authorization", bearer(userId, role)));
    }

    private ResultActions my(long userId, String role) throws Exception {
        return mvc.perform(get("/api/attendance/my").header("Authorization", bearer(userId, role)));
    }

    /** Pairs of (studentId, status, note). */
    private static String marks(Object... triples) {
        StringBuilder json = new StringBuilder("{\"marks\":[");
        for (int i = 0; i < triples.length; i += 3) {
            if (i > 0) {
                json.append(',');
            }
            Object note = triples[i + 2];
            json.append("{\"studentId\":%s,\"status\":\"%s\",\"note\":%s}"
                    .formatted(triples[i], triples[i + 1], note == null ? "null" : "\"" + note + "\""));
        }
        return json.append("]}").toString();
    }

    private long rowsOf(Lesson lesson) {
        return jdbc.sql("select count(*) from attendance_records where lesson_id = :id")
                .param("id", lesson.getId())
                .query(Long.class)
                .single();
    }

    private String bearer(long userId, String role) {
        return TestTokens.bearer(encoder, properties, userId, role);
    }
}
