package app.flow.learning.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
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
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.Practice;
import app.flow.learning.domain.Room;
import app.flow.learning.domain.RoomRepository;
import app.flow.learning.domain.StudyGroup;
import app.flow.learning.domain.StudyGroupRepository;
import app.flow.learning.domain.Subject;
import app.flow.learning.domain.SubjectRepository;
import java.time.Instant;
import java.time.OffsetDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Who sees which lessons, over HTTP. Wednesday 2026-05-20 (Bishkek, UTC+6):
 *
 * <pre>
 *   group A (D-23-2): 05:30 Типографика (t1) · 10:00 Типографика (t1) · 12:00 Английский (t2) · Thu 10:00 Типографика
 *   group B (D-23-1): 10:00 UX-UI (t2)
 * </pre>
 */
@IntegrationTest
@Transactional
class ScheduleApiIT {

    private static final String WEDNESDAY = "2026-05-20";

    private final MockMvc mvc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final UserRepository users;
    private final StudyGroupRepository groups;
    private final SubjectRepository subjects;
    private final RoomRepository rooms;
    private final CourseOfferingRepository courses;
    private final LessonRepository lessons;

    private StudyGroup groupA;
    private StudyGroup groupB;
    private long studentA;
    private long teacher2;
    private long curatorA;
    private long admin;

    @Autowired
    ScheduleApiIT(
            MockMvc mvc,
            JwtEncoder encoder,
            JwtProperties properties,
            UserRepository users,
            StudyGroupRepository groups,
            SubjectRepository subjects,
            RoomRepository rooms,
            CourseOfferingRepository courses,
            LessonRepository lessons) {
        this.mvc = mvc;
        this.encoder = encoder;
        this.properties = properties;
        this.users = users;
        this.groups = groups;
        this.subjects = subjects;
        this.rooms = rooms;
        this.courses = courses;
        this.lessons = lessons;
    }

    @BeforeEach
    void seed() {
        Instant now = Instant.now();
        groupA = groups.save(new StudyGroup("D-23-2", now));
        groupB = groups.save(new StudyGroup("D-23-1", now));
        long teacher1 = users.save(new Teacher("t1@flow.kg", "$2a$10$x", "Шамилова Аяна", "Дизайн", now))
                .getId();
        teacher2 = users.save(new Teacher("t2@flow.kg", "$2a$10$x", "Данияров Азамат", "ИТ", now))
                .getId();
        studentA = users.save(new Student("s@flow.kg", "$2a$10$x", "Гузеля К.", groupA.getId(), now))
                .getId();
        curatorA = users.save(new Curator("c@flow.kg", "$2a$10$x", "Куратор", null, now))
                .getId();
        admin = users.save(new Admin("a@flow.kg", "$2a$10$x", "Админ", now)).getId();
        groupA.assignCurator(curatorA);

        Room room209 = rooms.save(new Room("209", 30, now));
        Room room107 = rooms.save(new Room("107", 20, now));
        CourseOffering typographyA =
                courses.save(new CourseOffering(groupA, subjects.save(new Subject("Типографика", now)), teacher1, now));
        CourseOffering englishA = courses.save(
                new CourseOffering(groupA, subjects.save(new Subject("Английский язык", now)), teacher2, now));
        CourseOffering uxB =
                courses.save(new CourseOffering(groupB, subjects.save(new Subject("UX-UI", now)), teacher2, now));

        lessons.saveAndFlush(new Lecture(typographyA, room209, at("20", "05:30"), at("20", "06:30"), null, now));
        lessons.saveAndFlush(new Lecture(typographyA, room209, at("20", "10:00"), at("20", "11:30"), null, now));
        lessons.saveAndFlush(new Practice(englishA, room107, at("20", "12:00"), at("20", "13:00"), null, now));
        lessons.saveAndFlush(new Lecture(typographyA, room209, at("21", "10:00"), at("21", "11:00"), null, now));
        lessons.saveAndFlush(new Practice(uxB, room107, at("20", "10:00"), at("20", "11:00"), null, now));
    }

    @Test
    void should_returnOwnGroupDayInOrder_when_studentAsks() throws Exception {
        schedule(studentA, "STUDENT", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-05-19T18:00:00Z"))
                .andExpect(jsonPath("$.lessons", hasSize(3)))
                .andExpect(
                        jsonPath("$.lessons[*].subjectName", contains("Типографика", "Типографика", "Английский язык")))
                .andExpect(jsonPath("$.lessons[1].teacherName").value("Шамилова Аяна"))
                .andExpect(jsonPath("$.lessons[1].roomCode").value("209"))
                .andExpect(jsonPath("$.lessons[1].type").value("LECTURE"));
    }

    @Test
    void should_putEarlyMorningLessonOnLocalDay_when_itIsPreviousDayInUtc() throws Exception {
        // 05:30 in Bishkek is 23:30 UTC on May 19, but it belongs to the local Wednesday.
        schedule(studentA, "STUDENT", "")
                .andExpect(jsonPath("$.lessons[0].startsAt").value("2026-05-19T23:30:00Z"));
    }

    @Test
    void should_returnWholeWeek_when_periodWeek() throws Exception {
        schedule(studentA, "STUDENT", "&period=WEEK")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.from").value("2026-05-17T18:00:00Z"))
                .andExpect(jsonPath("$.lessons", hasSize(4)));
    }

    @Test
    void should_return403_when_studentAsksForAnotherGroup() throws Exception {
        schedule(studentA, "STUDENT", "&groupId=" + groupB.getId())
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.detail").value("Студент видит только расписание своей группы"));
    }

    @Test
    void should_returnOwnLessonsAcrossGroups_when_teacherAsks() throws Exception {
        schedule(teacher2, "TEACHER", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessons[*].groupCode", contains("D-23-1", "D-23-2")))
                .andExpect(jsonPath("$.lessons[*].subjectName", contains("UX-UI", "Английский язык")));
    }

    @Test
    void should_return403_when_teacherFiltersByGroup() throws Exception {
        schedule(teacher2, "TEACHER", "&groupId=" + groupA.getId()).andExpect(status().isForbidden());
    }

    @Test
    void should_returnCuratedGroup_when_curatorAsks() throws Exception {
        schedule(curatorA, "CURATOR", "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessons", hasSize(3)))
                .andExpect(jsonPath("$.lessons[*].groupCode", contains("D-23-2", "D-23-2", "D-23-2")));
    }

    @Test
    void should_return403_when_curatorAsksForForeignGroup() throws Exception {
        schedule(curatorA, "CURATOR", "&groupId=" + groupB.getId()).andExpect(status().isForbidden());
    }

    @Test
    void should_requireGroup_when_adminAsks() throws Exception {
        schedule(admin, "ADMIN", "").andExpect(status().isBadRequest());
        schedule(admin, "ADMIN", "&groupId=" + groupB.getId())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lessons[*].subjectName", contains("UX-UI")));
    }

    @Test
    void should_listOwnGroupCourses_when_studentAsksForMyCourses() throws Exception {
        mvc.perform(get("/api/courses/my").header("Authorization", bearer(studentA, "STUDENT")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[*].subjectName", contains("Английский язык", "Типографика")))
                .andExpect(jsonPath("$[1].teacherName").value("Шамилова Аяна"));
    }

    @Test
    void should_return401_when_noToken() throws Exception {
        mvc.perform(get("/api/schedule")).andExpect(status().isUnauthorized());
    }

    @Test
    void should_return400_when_periodUnknown() throws Exception {
        schedule(studentA, "STUDENT", "&period=MONTH").andExpect(status().isBadRequest());
    }

    private ResultActions schedule(long userId, String role, String extraQuery) throws Exception {
        return mvc.perform(
                get("/api/schedule?date=" + WEDNESDAY + extraQuery).header("Authorization", bearer(userId, role)));
    }

    private String bearer(long userId, String role) {
        return TestTokens.bearer(encoder, properties, userId, role);
    }

    /** Bishkek local time on 2026-05-{day}. */
    private static Instant at(String day, String time) {
        return OffsetDateTime.parse("2026-05-" + day + "T" + time + ":00+06:00").toInstant();
    }
}
