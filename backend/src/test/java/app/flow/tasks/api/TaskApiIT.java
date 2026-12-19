package app.flow.tasks.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

/** Tasks and grades over HTTP, including who may do what. */
@IntegrationTest
@Transactional
class TaskApiIT {

    private static final String DEADLINE = "2026-12-30T18:00:00+06:00";

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long anna;
    private long boris;
    private long outsider;
    private long teacher;
    private long otherTeacher;
    private long course;
    private long lab;
    private long lecture;

    @Autowired
    TaskApiIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        long otherGroup = id("insert into study_groups (code) values ('D-23-1') returning id");
        anna = student("anna@flow.kg", "Анна", group);
        boris = student("boris@flow.kg", "Борис", group);
        outsider = student("vera@flow.kg", "Вера", otherGroup);
        teacher = teacher("t@flow.kg", "Шамилова Аяна");
        otherTeacher = teacher("t2@flow.kg", "Данияров Азамат");
        long subject = id("insert into subjects (name) values ('Веб-разработка') returning id");
        long room = id("insert into rooms (code) values ('209') returning id");
        course = id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                .formatted(group, subject, teacher));
        lab = lesson("LAB_WORK", group, room, "10:00", "12:00");
        lecture = lesson("LECTURE", group, room, "13:00", "14:30");
    }

    // --- creation and rights --------------------------------------------------------------------------------------

    @Test
    void should_createPersonalTask_when_student() throws Exception {
        as(anna, post("/api/tasks/personal"), "{\"title\": \"Купить тетради\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("PERSONAL"))
                .andExpect(jsonPath("$.requiresReview").value(false))
                .andExpect(jsonPath("$.assignments", hasSize(1)))
                .andExpect(jsonPath("$.assignments[0].student.fullName").value("Анна"));
    }

    @Test
    void should_return403_when_teacherCreatesPersonalTask() throws Exception {
        as(teacher, post("/api/tasks/personal"), "{\"title\": \"x\"}").andExpect(status().isForbidden());
    }

    @Test
    void should_assignWholeGroupAndShowCard_when_teacherCreatesTaskWithoutStudents() throws Exception {
        as(teacher, post("/api/tasks/teacher"), courseTask("Вёрстка лендинга", null, null))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.kind").value("TEACHER"))
                .andExpect(jsonPath("$.subjectName").value("Веб-разработка"))
                .andExpect(jsonPath("$.assignments", hasSize(2)));

        as(anna, get("/api/tasks/my"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].title").value("Вёрстка лендинга"))
                .andExpect(jsonPath("$.items[0].status").value("TODO"))
                .andExpect(jsonPath("$.items[0].author.fullName").value("Шамилова Аяна"))
                .andExpect(jsonPath("$.items[0].deadline").value("2026-12-30T12:00:00Z"));
    }

    @Test
    void should_return403_when_otherTeacherOrStudentCreatesCourseTask() throws Exception {
        as(otherTeacher, post("/api/tasks/teacher"), courseTask("x", null, null))
                .andExpect(status().isForbidden());
        as(anna, post("/api/tasks/teacher"), courseTask("x", null, null)).andExpect(status().isForbidden());
    }

    @Test
    void should_return400_when_studentOutsideGroupOrTeamTooSmall() throws Exception {
        as(teacher, post("/api/tasks/teacher"), courseTask("x", "[%d]".formatted(outsider), null))
                .andExpect(status().isBadRequest());
        as(teacher, post("/api/tasks/group"), courseTask("x", "[%d]".formatted(anna), null))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("at least 2")));
    }

    @Test
    void should_linkOnlyGradedLessonOfCourse_when_creatingTeacherTask() throws Exception {
        as(teacher, post("/api/tasks/teacher"), courseTask("Лаба", null, lab))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.lessonId").value(lab));
        as(teacher, post("/api/tasks/teacher"), courseTask("Лекция", null, lecture))
                .andExpect(status().isBadRequest());
    }

    @Test
    void should_return400WithFieldErrors_when_bodyInvalid() throws Exception {
        as(teacher, post("/api/tasks/teacher"), "{\"title\": \"\", \"maxScore\": 10.555}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.title").exists())
                .andExpect(jsonPath("$.errors.courseId").exists())
                .andExpect(jsonPath("$.errors.deadline").exists())
                .andExpect(jsonPath("$.errors.maxScore").exists());
    }

    // --- status flow and grades -----------------------------------------------------------------------------------

    @Test
    void should_walkReviewAndGrade_when_studentSubmitsAndTeacherAccepts() throws Exception {
        long task = createTeacherTask();

        as(anna, post("/api/tasks/%d/advance".formatted(task)), null).andExpect(status().isOk());
        as(anna, post("/api/tasks/%d/advance".formatted(task)), null)
                .andExpect(jsonPath("$.assignments[0].status").value("SUBMITTED"));
        as(anna, post("/api/tasks/%d/advance".formatted(task)), null).andExpect(status().isConflict());

        as(teacher, post("/api/tasks/%d/assignments/%d/accept".formatted(task, anna)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignments[0].status").value("DONE"));
        as(teacher, put("/api/tasks/%d/assignments/%d/score".formatted(task, anna)), "{\"score\": 8}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignments[0].score").value(8));

        as(boris, get("/api/tasks/" + task), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignments[0].score").value(nullValue()));
        as(teacher, get("/api/courses/%d/grades".formatted(course)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].student.fullName").value("Анна"))
                .andExpect(jsonPath("$[0].finalPercent").value(80.0))
                .andExpect(jsonPath("$[1].finalPercent").value(nullValue()));
        as(anna, get("/api/courses/%d/grades/my".formatted(course)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gradedWorks").value(1))
                .andExpect(jsonPath("$.finalPercent").value(80.0));
        // 80% is a B: 3 points on the 4.0 scale; Борис has nothing graded yet.
        as(anna, get("/api/grades/my/gpa"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gpa").value(3.0))
                .andExpect(jsonPath("$.maxPoints").value(4.0))
                .andExpect(jsonPath("$.courses[0].subjectName").value("Веб-разработка"))
                .andExpect(jsonPath("$.courses[0].points").value(3));
        as(boris, get("/api/grades/my/gpa"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.gpa").value(nullValue()))
                .andExpect(jsonPath("$.courses[0].finalPercent").value(nullValue()));
        as(teacher, get("/api/grades/my/gpa"), null).andExpect(status().isForbidden());
    }

    @Test
    void should_sendWorkBack_when_teacherReturnsSubmission() throws Exception {
        long task = createTeacherTask();
        as(anna, post("/api/tasks/%d/advance".formatted(task)), null);
        as(anna, post("/api/tasks/%d/advance".formatted(task)), null);

        as(teacher, post("/api/tasks/%d/assignments/%d/send-back".formatted(task, anna)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignments[0].status").value("IN_PROGRESS"));
    }

    @Test
    void should_showSubmissionToAuthorAndStudentOnly_when_studentHandsInLink() throws Exception {
        long task = createTeacherTask();
        as(anna, post("/api/tasks/%d/advance".formatted(task)), null);

        as(anna, post("/api/tasks/%d/advance".formatted(task)), """
                        {"submissionLink": "https://github.com/anna/essay", "submissionComment": "Готово"}
                        """)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assignments[0].status").value("SUBMITTED"))
                .andExpect(jsonPath("$.assignments[0].submissionLink").value("https://github.com/anna/essay"));

        as(teacher, get("/api/tasks/" + task), null)
                .andExpect(jsonPath("$.assignments[0].submissionLink").value("https://github.com/anna/essay"))
                .andExpect(jsonPath("$.assignments[0].submissionComment").value("Готово"));
        as(boris, get("/api/tasks/" + task), null)
                .andExpect(jsonPath("$.assignments[0].submissionLink").value(nullValue()))
                .andExpect(jsonPath("$.assignments[0].submissionComment").value(nullValue()));
    }

    @Test
    void should_return400_when_linkIsNotWebOrStepIsNotHandingIn() throws Exception {
        long task = createTeacherTask();
        String link = "{\"submissionLink\": \"https://github.com/anna/essay\"}";

        as(anna, post("/api/tasks/%d/advance".formatted(task)), link).andExpect(status().isBadRequest());
        as(anna, post("/api/tasks/%d/advance".formatted(task)), null);
        as(anna, post("/api/tasks/%d/advance".formatted(task)), "{\"submissionLink\": \"javascript:alert(1)\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value(containsString("https://")));
        as(anna, get("/api/tasks/" + task), null)
                .andExpect(jsonPath("$.assignments[0].status").value("IN_PROGRESS"));
    }

    @Test
    void should_rejectScore_when_notAcceptedOrAboveMaximum() throws Exception {
        long task = createTeacherTask();
        as(teacher, put("/api/tasks/%d/assignments/%d/score".formatted(task, anna)), "{\"score\": 5}")
                .andExpect(status().isConflict());

        as(anna, post("/api/tasks/%d/advance".formatted(task)), null);
        as(anna, post("/api/tasks/%d/advance".formatted(task)), null);
        as(teacher, post("/api/tasks/%d/assignments/%d/accept".formatted(task, anna)), null);
        as(teacher, put("/api/tasks/%d/assignments/%d/score".formatted(task, anna)), "{\"score\": 11}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void should_return403_when_nonAuthorReviews() throws Exception {
        long task = createTeacherTask();

        as(otherTeacher, post("/api/tasks/%d/assignments/%d/accept".formatted(task, anna)), null)
                .andExpect(status().isForbidden());
    }

    @Test
    void should_hideTask_when_userNotInvolved() throws Exception {
        long task = createTeacherTask();

        as(outsider, get("/api/tasks/" + task), null).andExpect(status().isNotFound());
        as(outsider, post("/api/tasks/%d/advance".formatted(task)), null).andExpect(status().isNotFound());
    }

    @Test
    void should_filterMyTasks_when_doneAndKindGiven() throws Exception {
        long personal = createdId(anna, "/api/tasks/personal", "{\"title\": \"Своё\"}");
        createTeacherTask();
        as(anna, post("/api/tasks/%d/advance".formatted(personal)), null);
        as(anna, post("/api/tasks/%d/advance".formatted(personal)), null);

        as(anna, get("/api/tasks/my?done=true"), null)
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].kind").value("PERSONAL"));
        as(anna, get("/api/tasks/my?done=false&kind=TEACHER&kind=GROUP"), null)
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].kind").value("TEACHER"))
                .andExpect(jsonPath("$.total").value(1));
    }

    @Test
    void should_countProgress_when_authorListsOwnTasks() throws Exception {
        long task = createTeacherTask();
        as(anna, post("/api/tasks/%d/advance".formatted(task)), null);
        as(anna, post("/api/tasks/%d/advance".formatted(task)), null);

        as(teacher, get("/api/tasks/authored"), null)
                .andExpect(jsonPath("$.items[0].assigned").value(2))
                .andExpect(jsonPath("$.items[0].submitted").value(1))
                .andExpect(jsonPath("$.items[0].done").value(0));
    }

    // --- grading policy -------------------------------------------------------------------------------------------

    @Test
    void should_changeGradingPolicy_when_courseTeacher() throws Exception {
        as(anna, get("/api/courses/%d/grading-policy".formatted(course)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.method").value("WEIGHTED"));

        as(teacher, put("/api/courses/%d/grading-policy".formatted(course)), "{\"method\": \"BEST_N\", \"bestN\": 2}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.bestN").value(2));
        as(teacher, put("/api/courses/%d/grading-policy".formatted(course)), "{\"method\": \"BEST_N\"}")
                .andExpect(status().isBadRequest());
        as(anna, put("/api/courses/%d/grading-policy".formatted(course)), "{\"method\": \"SIMPLE\"}")
                .andExpect(status().isForbidden());
        as(outsider, get("/api/courses/%d/grading-policy".formatted(course)), null)
                .andExpect(status().isForbidden());
    }

    @Test
    void should_showGradesReadOnly_when_curatorOfCourseGroup() throws Exception {
        long group = jdbc.sql("select group_id from course_offerings where id = :c")
                .param("c", course)
                .query(Long.class)
                .single();
        long curator = curator("c@flow.kg", group);

        as(curator, get("/api/courses/%d/grades".formatted(course)), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)));
        as(curator, put("/api/courses/%d/grading-policy".formatted(course)), "{\"method\": \"SIMPLE\"}")
                .andExpect(status().isForbidden());
    }

    @Test
    void should_return403OnGrades_when_curatorOfOtherGroup() throws Exception {
        long otherGroup = id("insert into study_groups (code) values ('D-23-3') returning id");
        long curator = curator("c2@flow.kg", otherGroup);

        as(curator, get("/api/courses/%d/grades".formatted(course)), null).andExpect(status().isForbidden());
    }

    @Test
    void should_return403OnGrades_when_student() throws Exception {
        as(anna, get("/api/courses/%d/grades".formatted(course)), null).andExpect(status().isForbidden());
    }

    @Test
    void should_describeEveryTaskEndpoint_when_openApiRequested() throws Exception {
        var spec = mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
        for (String path : new String[] {
            "/api/tasks/my",
            "/api/tasks/authored",
            "/api/tasks/{taskId}",
            "/api/tasks/personal",
            "/api/tasks/teacher",
            "/api/tasks/group",
            "/api/tasks/{taskId}/advance",
            "/api/tasks/{taskId}/assignments/{studentId}/accept",
            "/api/tasks/{taskId}/assignments/{studentId}/send-back",
            "/api/tasks/{taskId}/assignments/{studentId}/score",
            "/api/courses/{courseId}/grading-policy",
            "/api/courses/{courseId}/grades",
            "/api/courses/{courseId}/grades/my"
        }) {
            spec.andExpect(jsonPath("$.paths['" + path + "']").exists());
        }
    }

    @Test
    void should_return401_when_noToken() throws Exception {
        mvc.perform(get("/api/tasks/my")).andExpect(status().isUnauthorized());
    }

    // --- helpers ----------------------------------------------------------------------------------------------------

    private long createTeacherTask() throws Exception {
        return createdId(teacher, "/api/tasks/teacher", courseTask("Эссе", null, null));
    }

    private long createdId(long user, String url, String json) throws Exception {
        String body = as(user, post(url), json)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(body, "$.taskId")).longValue();
    }

    private String courseTask(String title, String studentIds, Long lessonId) {
        return """
                {"title": "%s", "courseId": %d, "deadline": "%s", "maxScore": 10,
                 "studentIds": %s, "lessonId": %s}
                """.formatted(title, course, DEADLINE, studentIds, lessonId);
    }

    private ResultActions as(long userId, MockHttpServletRequestBuilder request, String json) throws Exception {
        request.header("Authorization", TestTokens.bearer(encoder, properties, userId, roleOf(userId)));
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    private String roleOf(long userId) {
        return jdbc.sql("select role from users where id = :id")
                .param("id", userId)
                .query(String.class)
                .single();
    }

    private long curator(String email, long group) {
        long curator = id("insert into users (role, email, password_hash, full_name) "
                + "values ('CURATOR', '%s', 'x', 'Куратор') returning id".formatted(email));
        jdbc.sql("update study_groups set curator_id = :c where id = :g")
                .param("c", curator)
                .param("g", group)
                .update();
        return curator;
    }

    private long student(String email, String name, long group) {
        return jdbc.sql("""
                        insert into users (role, email, password_hash, full_name, group_id)
                        values ('STUDENT', :email, 'x', :name, :group) returning id""")
                .param("email", email)
                .param("name", name)
                .param("group", group)
                .query(Long.class)
                .single();
    }

    private long teacher(String email, String name) {
        return jdbc.sql("""
                        insert into users (role, email, password_hash, full_name, department)
                        values ('TEACHER', :email, 'x', :name, 'ИТ') returning id""")
                .param("email", email)
                .param("name", name)
                .query(Long.class)
                .single();
    }

    private long lesson(String type, long group, long room, String from, String to) {
        return id("""
                insert into lessons (lesson_type, course_offering_id, group_id, teacher_id, room_id, starts_at, ends_at)
                values ('%s', %d, %d, %d, %d, '2026-05-20T%s:00+06', '2026-05-20T%s:00+06') returning id""".formatted(type, course, group, teacher, room, from, to));
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
