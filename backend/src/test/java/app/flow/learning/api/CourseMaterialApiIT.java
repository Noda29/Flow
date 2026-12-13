package app.flow.learning.api;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import app.flow.learning.domain.CourseMaterial;
import app.flow.learning.domain.CourseMaterialRepository;
import app.flow.learning.domain.CourseOffering;
import app.flow.learning.domain.CourseOfferingRepository;
import app.flow.learning.domain.Lecture;
import app.flow.learning.domain.Lesson;
import app.flow.learning.domain.LessonRepository;
import app.flow.learning.domain.MaterialKind;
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
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

/**
 * Role matrix of the materials API. Course "Типографика" is taught by teacher1 to group A (curated by curatorA);
 * group B, teacher2 and curatorB are outsiders. Roles in the token are deliberately the real ones: the service reads
 * them from the database anyway.
 */
@IntegrationTest
@Transactional
class CourseMaterialApiIT {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final String URL = "https://drive.example.com/typography.pdf";

    private final MockMvc mvc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;
    private final UserRepository users;
    private final StudyGroupRepository groups;
    private final SubjectRepository subjects;
    private final RoomRepository rooms;
    private final CourseOfferingRepository courses;
    private final LessonRepository lessons;
    private final CourseMaterialRepository materials;

    private long studentA;
    private long studentB;
    private long teacher1;
    private long teacher2;
    private long curatorA;
    private long curatorB;
    private long admin;
    private CourseOffering typography;
    private Lesson typographyLesson;
    private Lesson foreignLesson;
    private CourseMaterial slides;

    @Autowired
    CourseMaterialApiIT(
            MockMvc mvc,
            JwtEncoder encoder,
            JwtProperties properties,
            UserRepository users,
            StudyGroupRepository groups,
            SubjectRepository subjects,
            RoomRepository rooms,
            CourseOfferingRepository courses,
            LessonRepository lessons,
            CourseMaterialRepository materials) {
        this.mvc = mvc;
        this.encoder = encoder;
        this.properties = properties;
        this.users = users;
        this.groups = groups;
        this.subjects = subjects;
        this.rooms = rooms;
        this.courses = courses;
        this.lessons = lessons;
        this.materials = materials;
    }

    @BeforeEach
    void seed() {
        StudyGroup groupA = groups.save(new StudyGroup("D-23-2", NOW));
        StudyGroup groupB = groups.save(new StudyGroup("D-23-1", NOW));
        teacher1 = users.save(new Teacher("t1@flow.kg", "$2a$10$x", "Шамилова Аяна", "Дизайн", NOW))
                .getId();
        teacher2 = users.save(new Teacher("t2@flow.kg", "$2a$10$x", "Данияров Азамат", "ИТ", NOW))
                .getId();
        studentA = users.save(new Student("sa@flow.kg", "$2a$10$x", "Студент А", groupA.getId(), NOW))
                .getId();
        studentB = users.save(new Student("sb@flow.kg", "$2a$10$x", "Студент Б", groupB.getId(), NOW))
                .getId();
        curatorA = users.save(new Curator("ca@flow.kg", "$2a$10$x", "Куратор А", null, NOW))
                .getId();
        curatorB = users.save(new Curator("cb@flow.kg", "$2a$10$x", "Куратор Б", null, NOW))
                .getId();
        admin = users.save(new Admin("a@flow.kg", "$2a$10$x", "Админ", NOW)).getId();
        groupA.assignCurator(curatorA);
        groupB.assignCurator(curatorB);

        Room room = rooms.save(new Room("209", 30, NOW));
        typography =
                courses.save(new CourseOffering(groupA, subjects.save(new Subject("Типографика", NOW)), teacher1, NOW));
        CourseOffering ux =
                courses.save(new CourseOffering(groupB, subjects.save(new Subject("UX-UI", NOW)), teacher2, NOW));
        Instant start = Instant.parse("2026-05-20T04:00:00Z");
        typographyLesson =
                lessons.saveAndFlush(new Lecture(typography, room, start, start.plus(Duration.ofHours(1)), null, NOW));
        foreignLesson = lessons.saveAndFlush(
                new Lecture(ux, room, start.plus(Duration.ofHours(2)), start.plus(Duration.ofHours(3)), null, NOW));

        materials.save(new CourseMaterial(typography, null, teacher1, "Программа курса", MaterialKind.FILE, URL, NOW));
        slides = materials.save(new CourseMaterial(
                typography, typographyLesson, teacher1, "Слайды", MaterialKind.LINK, URL, NOW.plusSeconds(60)));
    }

    // --- GET: who may read --------------------------------------------------------------------------------------

    @Test
    void should_listNewestFirstWithAuthor_when_studentOfGroup() throws Exception {
        list(studentA, "STUDENT")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", contains("Слайды", "Программа курса")))
                .andExpect(jsonPath("$[0].kind").value("LINK"))
                .andExpect(jsonPath("$[0].lessonId").value(typographyLesson.getId()))
                .andExpect(jsonPath("$[0].author").value("Шамилова Аяна"))
                .andExpect(jsonPath("$[0].url").value(URL))
                .andExpect(jsonPath("$[0].createdAt").value("2026-12-11T09:01:00Z"));
    }

    @Test
    void should_return403_when_studentOfAnotherGroup() throws Exception {
        list(studentB, "STUDENT").andExpect(status().isForbidden());
    }

    @Test
    void should_list_when_teacherOfCourse() throws Exception {
        list(teacher1, "TEACHER").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void should_return403_when_teacherOfAnotherCourse() throws Exception {
        list(teacher2, "TEACHER").andExpect(status().isForbidden());
    }

    @Test
    void should_list_when_curatorOfGroup() throws Exception {
        list(curatorA, "CURATOR").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void should_return403_when_curatorOfAnotherGroup() throws Exception {
        list(curatorB, "CURATOR").andExpect(status().isForbidden());
    }

    @Test
    void should_list_when_admin() throws Exception {
        list(admin, "ADMIN").andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)));
    }

    @Test
    void should_return404_when_courseUnknown() throws Exception {
        mvc.perform(get("/api/courses/{id}/materials", Long.MAX_VALUE)
                        .header("Authorization", bearer(studentA, "STUDENT")))
                .andExpect(status().isNotFound());
    }

    @Test
    void should_return401_when_noToken() throws Exception {
        mvc.perform(get("/api/courses/{id}/materials", typography.getId())).andExpect(status().isUnauthorized());
    }

    // --- POST: only the teacher of the course -------------------------------------------------------------------

    @Test
    void should_create_when_teacherOfCourse() throws Exception {
        create(teacher1, "TEACHER", body("Практика 1", "FILE", URL, typographyLesson.getId()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.title").value("Практика 1"))
                .andExpect(jsonPath("$.lessonId").value(typographyLesson.getId()))
                .andExpect(jsonPath("$.author").value("Шамилова Аяна"));

        list(studentA, "STUDENT").andExpect(jsonPath("$", hasSize(3)));
    }

    @Test
    void should_return403OnCreate_when_notTeacherOfCourse() throws Exception {
        create(studentA, "STUDENT", body("X", "LINK", URL, null)).andExpect(status().isForbidden());
        create(teacher2, "TEACHER", body("X", "LINK", URL, null)).andExpect(status().isForbidden());
        create(curatorA, "CURATOR", body("X", "LINK", URL, null)).andExpect(status().isForbidden());
        create(admin, "ADMIN", body("X", "LINK", URL, null)).andExpect(status().isForbidden());
    }

    @Test
    void should_return400_when_lessonOfAnotherCourse() throws Exception {
        create(teacher1, "TEACHER", body("X", "LINK", URL, foreignLesson.getId()))
                .andExpect(status().isBadRequest())
                .andExpect(
                        jsonPath("$.detail").value("Занятие " + foreignLesson.getId() + " не относится к этому курсу"));
    }

    @Test
    void should_return400_when_urlNotHttpOrFieldsMissing() throws Exception {
        create(teacher1, "TEACHER", body("X", "LINK", "javascript:alert(1)", null))
                .andExpect(status().isBadRequest());
        create(teacher1, "TEACHER", "{\"title\":\"\",\"url\":\"" + URL + "\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.kind").exists());
    }

    // --- DELETE: only the teacher of the course -----------------------------------------------------------------

    @Test
    void should_delete_when_teacherOfCourse() throws Exception {
        mvc.perform(delete("/api/courses/{c}/materials/{m}", typography.getId(), slides.getId())
                        .header("Authorization", bearer(teacher1, "TEACHER")))
                .andExpect(status().isNoContent());

        list(studentA, "STUDENT").andExpect(jsonPath("$[*].title", contains("Программа курса")));
    }

    @Test
    void should_return403OnDelete_when_notTeacherOfCourse() throws Exception {
        mvc.perform(delete("/api/courses/{c}/materials/{m}", typography.getId(), slides.getId())
                        .header("Authorization", bearer(studentA, "STUDENT")))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/courses/{c}/materials/{m}", typography.getId(), slides.getId())
                        .header("Authorization", bearer(teacher2, "TEACHER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void should_return404OnDelete_when_materialUnknown() throws Exception {
        mvc.perform(delete("/api/courses/{c}/materials/{m}", typography.getId(), Long.MAX_VALUE)
                        .header("Authorization", bearer(teacher1, "TEACHER")))
                .andExpect(status().isNotFound());
    }

    private ResultActions list(long userId, String role) throws Exception {
        return mvc.perform(
                get("/api/courses/{id}/materials", typography.getId()).header("Authorization", bearer(userId, role)));
    }

    private ResultActions create(long userId, String role, String json) throws Exception {
        return mvc.perform(post("/api/courses/{id}/materials", typography.getId())
                .header("Authorization", bearer(userId, role))
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private static String body(String title, String kind, String url, Long lessonId) {
        return """
                {"title":"%s","kind":"%s","url":"%s","lessonId":%s}""".formatted(title, kind, url, lessonId);
    }

    private String bearer(long userId, String role) {
        return TestTokens.bearer(encoder, properties, userId, role);
    }
}
