package app.flow.learning.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import app.flow.identity.domain.Curator;
import app.flow.identity.domain.Student;
import app.flow.identity.domain.Teacher;
import app.flow.identity.domain.UserRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** The admin's timetable workflow over HTTP, including double-booking conflicts and role checks. */
@IntegrationTest
@Transactional
class AdminLearningApiIT {

    private final MockMvc mvc;
    private final UserRepository users;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long teacher1;
    private long teacher2;
    private long curator;
    private long groupA;
    private long room209;
    private long room107;
    private long typographyA;
    private long englishB;

    @Autowired
    AdminLearningApiIT(MockMvc mvc, UserRepository users, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.users = users;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() throws Exception {
        Instant now = Instant.now();
        teacher1 = users.save(new Teacher("t1@flow.kg", "$2a$10$x", "Шамилова Аяна", "Дизайн", now))
                .getId();
        teacher2 = users.save(new Teacher("t2@flow.kg", "$2a$10$x", "Данияров Азамат", "ИТ", now))
                .getId();
        curator = users.save(new Curator("c@flow.kg", "$2a$10$x", "Куратор", null, now))
                .getId();

        groupA = createId("/api/admin/groups", "{\"code\": \"d-23-2\"}");
        long groupB = createId("/api/admin/groups", "{\"code\": \"D-23-1\"}");
        long typography = createId("/api/admin/subjects", "{\"name\": \"Типографика\"}");
        long english = createId("/api/admin/subjects", "{\"name\": \"Английский язык\"}");
        room209 = createId("/api/admin/rooms", "{\"code\": \"209\", \"capacity\": 30}");
        room107 = createId("/api/admin/rooms", "{\"code\": \"107\"}");
        typographyA = createId("/api/admin/courses", course(groupA, typography, teacher1));
        englishB = createId("/api/admin/courses", course(groupB, english, teacher2));
    }

    @Test
    void should_createLessonWithAllScheduleCardFields_when_slotFree() throws Exception {
        admin(post("/api/admin/lessons"), lesson(typographyA, room209, "LECTURE", "10:00", "11:30"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("LECTURE"))
                .andExpect(jsonPath("$.graded").value(false))
                .andExpect(jsonPath("$.startsAt").value("2026-05-20T04:00:00Z"))
                .andExpect(jsonPath("$.subjectName").value("Типографика"))
                .andExpect(jsonPath("$.groupCode").value("D-23-2"))
                .andExpect(jsonPath("$.roomCode").value("209"))
                .andExpect(jsonPath("$.teacherName").value("Шамилова Аяна"));
    }

    @Test
    void should_return409WithReadableMessage_when_roomDoubleBooked() throws Exception {
        admin(post("/api/admin/lessons"), lesson(typographyA, room209, "LECTURE", "10:00", "11:30"))
                .andExpect(status().isCreated());

        admin(post("/api/admin/lessons"), lesson(englishB, room209, "PRACTICE", "11:00", "12:00"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Аудитория уже занята в это время"));
    }

    @Test
    void should_return409_when_rescheduledIntoBusyRoom() throws Exception {
        admin(post("/api/admin/lessons"), lesson(typographyA, room209, "LECTURE", "10:00", "11:00"))
                .andExpect(status().isCreated());
        long english = createId("/api/admin/lessons", lesson(englishB, room107, "PRACTICE", "10:00", "11:00"));

        admin(put("/api/admin/lessons/" + english + "/schedule"), """
                        {"startsAt": "2026-05-20T10:30:00+06:00", "endsAt": "2026-05-20T11:30:00+06:00",
                         "roomId": %d}
                        """.formatted(room209))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Аудитория уже занята в это время"));
    }

    @Test
    void should_moveLesson_when_rescheduledIntoFreeSlot() throws Exception {
        long id = createId("/api/admin/lessons", lesson(typographyA, room209, "LECTURE", "10:00", "11:00"));

        admin(put("/api/admin/lessons/" + id + "/schedule"), """
                        {"startsAt": "2026-05-21T12:00:00+06:00", "endsAt": "2026-05-21T13:30:00+06:00"}
                        """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.startsAt").value("2026-05-21T06:00:00Z"))
                .andExpect(jsonPath("$.roomCode").value("209"));
    }

    @Test
    void should_return409_when_courseReassignedToBusyTeacher() throws Exception {
        admin(post("/api/admin/lessons"), lesson(typographyA, room209, "LECTURE", "10:00", "11:00"))
                .andExpect(status().isCreated());
        admin(post("/api/admin/lessons"), lesson(englishB, room107, "PRACTICE", "10:00", "11:00"))
                .andExpect(status().isCreated());

        // Teacher 2 already teaches English at 10:00, so they cannot take over typography at 10:00.
        admin(put("/api/admin/courses/" + typographyA + "/teacher"), "{\"teacherId\": %d}".formatted(teacher2))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Преподаватель уже ведёт занятие в это время"));
    }

    @Test
    void should_return400_when_lessonTooLongForItsType() throws Exception {
        admin(post("/api/admin/lessons"), lesson(typographyA, room209, "LECTURE", "10:00", "13:00"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void should_deleteLesson_when_exists() throws Exception {
        long id = createId("/api/admin/lessons", lesson(typographyA, room209, "EXAM", "09:00", "12:00"));

        mvc.perform(delete("/api/admin/lessons/" + id).header("Authorization", adminToken()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/lessons/" + id).header("Authorization", adminToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void should_return409_when_groupCodeExistsInAnotherCase() throws Exception {
        admin(post("/api/admin/groups"), "{\"code\": \"D-23-2\"}").andExpect(status().isConflict());
    }

    @Test
    void should_renameGroup_when_codeFree() throws Exception {
        admin(put("/api/admin/groups/" + groupA), "{\"code\": \"d-23-9\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("D-23-9"));
    }

    @Test
    void should_return409_when_groupRenamedToTakenCode() throws Exception {
        admin(put("/api/admin/groups/" + groupA), "{\"code\": \"d-23-1\"}").andExpect(status().isConflict());
    }

    @Test
    void should_deleteGroup_when_groupEmpty() throws Exception {
        long group = createId("/api/admin/groups", "{\"code\": \"D-24-9\"}");

        mvc.perform(delete("/api/admin/groups/" + group).header("Authorization", adminToken()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/groups/" + group).header("Authorization", adminToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void should_return409WithReason_when_deletingGroupWithStudents() throws Exception {
        long group = createId("/api/admin/groups", "{\"code\": \"D-24-8\"}");
        users.save(new Student("s@flow.kg", "$2a$10$x", "Студент", group, Instant.now()));

        mvc.perform(delete("/api/admin/groups/" + group).header("Authorization", adminToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("студенты")));
    }

    @Test
    void should_return409WithReason_when_deletingGroupWithCourses() throws Exception {
        mvc.perform(delete("/api/admin/groups/" + groupA).header("Authorization", adminToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("курсы")));
    }

    @Test
    void should_renameSubject_when_nameFree() throws Exception {
        long subject = createId("/api/admin/subjects", "{\"name\": \"Истори дизайна\"}");

        admin(put("/api/admin/subjects/" + subject), "{\"name\": \"История дизайна\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("История дизайна"));
        admin(put("/api/admin/subjects/" + subject), "{\"name\": \"Типографика\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void should_deleteSubjectOnlyWhenUnused_when_deleting() throws Exception {
        long unused = createId("/api/admin/subjects", "{\"name\": \"Черчение\"}");
        long used = ((Number) JsonPath.read(
                        mvc.perform(get("/api/admin/courses").header("Authorization", adminToken()))
                                .andReturn()
                                .getResponse()
                                .getContentAsString(),
                        "$.items[0].subjectId"))
                .longValue();

        mvc.perform(delete("/api/admin/subjects/" + used).header("Authorization", adminToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("курсах")));
        mvc.perform(delete("/api/admin/subjects/" + unused).header("Authorization", adminToken()))
                .andExpect(status().isNoContent());
    }

    @Test
    void should_replaceRoomFields_when_updated() throws Exception {
        admin(put("/api/admin/rooms/" + room209), "{\"code\": \"210\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("210"))
                .andExpect(jsonPath("$.capacity").doesNotExist());
        admin(put("/api/admin/rooms/" + room209), "{\"code\": \"107\", \"capacity\": 20}")
                .andExpect(status().isConflict());
    }

    @Test
    void should_deleteRoomOnlyWithoutLessons_when_deleting() throws Exception {
        admin(post("/api/admin/lessons"), lesson(typographyA, room209, "LECTURE", "10:00", "11:30"))
                .andExpect(status().isCreated());

        mvc.perform(delete("/api/admin/rooms/" + room209).header("Authorization", adminToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("занятия")));
        mvc.perform(delete("/api/admin/rooms/" + room107).header("Authorization", adminToken()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/rooms/" + room107).header("Authorization", adminToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void should_deleteCourseOnlyWithoutLessons_when_deleting() throws Exception {
        long lesson = createId("/api/admin/lessons", lesson(typographyA, room209, "LECTURE", "10:00", "11:30"));

        mvc.perform(delete("/api/admin/courses/" + typographyA).header("Authorization", adminToken()))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value(org.hamcrest.Matchers.containsString("занятия")));

        mvc.perform(delete("/api/admin/lessons/" + lesson).header("Authorization", adminToken()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/courses/" + typographyA).header("Authorization", adminToken()))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/admin/courses/" + typographyA).header("Authorization", adminToken()))
                .andExpect(status().isNotFound());
    }

    @Test
    void should_return400_when_courseTeacherIsNotTeacher() throws Exception {
        long subject = createId("/api/admin/subjects", "{\"name\": \"История дизайна\"}");
        long group = createId("/api/admin/groups", "{\"code\": \"D-24-1\"}");

        admin(post("/api/admin/courses"), course(group, subject, curator))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Пользователь " + curator + " не преподаватель"));
    }

    @Test
    void should_assignOnlyCurators_when_settingGroupCurator() throws Exception {
        long group = createId("/api/admin/groups", "{\"code\": \"D-24-2\"}");

        admin(put("/api/admin/groups/" + group + "/curator"), "{\"curatorId\": %d}".formatted(teacher1))
                .andExpect(status().isBadRequest());
        admin(put("/api/admin/groups/" + group + "/curator"), "{\"curatorId\": %d}".formatted(curator))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.curatorId").value(curator));
    }

    @Test
    void should_listCoursesWithNamesAndPaging_when_requested() throws Exception {
        mvc.perform(get("/api/admin/courses?page=0&size=1").header("Authorization", adminToken()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].groupCode").value("D-23-1"))
                .andExpect(jsonPath("$.items[0].teacherName").value("Данияров Азамат"))
                .andExpect(jsonPath("$.total").value(2));
    }

    @Test
    void should_return400_when_pageSizeTooLarge() throws Exception {
        mvc.perform(get("/api/admin/groups?size=1000").header("Authorization", adminToken()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void should_return403_when_teacherCallsAdminApi() throws Exception {
        mvc.perform(get("/api/admin/groups")
                        .header("Authorization", TestTokens.bearer(encoder, properties, teacher1, "TEACHER")))
                .andExpect(status().isForbidden());
    }

    // --- helpers ----------------------------------------------------------------------------------------------------

    private ResultActions admin(MockHttpServletRequestBuilder request, String json) throws Exception {
        return mvc.perform(request.header("Authorization", adminToken())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json));
    }

    private long createId(String url, String json) throws Exception {
        String body = admin(post(url), json)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(body, "$.id")).longValue();
    }

    private String adminToken() {
        return TestTokens.bearer(encoder, properties, 1L, "ADMIN");
    }

    private static String course(long groupId, long subjectId, long teacherId) {
        return "{\"groupId\": %d, \"subjectId\": %d, \"teacherId\": %d}".formatted(groupId, subjectId, teacherId);
    }

    /** Lesson on 2026-05-20 with Bishkek local times. */
    private static String lesson(long courseId, long roomId, String type, String from, String to) {
        return """
                {"courseId": %d, "roomId": %d, "type": "%s",
                 "startsAt": "2026-05-20T%s:00+06:00", "endsAt": "2026-05-20T%s:00+06:00"}
                """.formatted(courseId, roomId, type, from, to);
    }
}
