package app.flow.calendar.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import app.flow.TestTokens;
import app.flow.config.JwtProperties;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

@IntegrationTest
@Transactional
class CalendarApiIT {

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long group;
    private long anna;
    private long boris;
    private long curator;

    @Autowired
    CalendarApiIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        group = id("insert into study_groups (code) values ('D-23-2') returning id");
        anna = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'anna@flow.kg', 'x', 'Анна', %d) returning id")
                .formatted(group));
        boris = id(("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', 'boris@flow.kg', 'x', 'Борис', %d) returning id")
                .formatted(group));
        curator = id("insert into users (role, email, password_hash, full_name) "
                + "values ('CURATOR', 'c@flow.kg', 'x', 'Куратор') returning id");
        jdbc.sql("update study_groups set curator_id = :c where id = :g")
                .param("c", curator)
                .param("g", group)
                .update();
    }

    @Test
    void should_showCuratorsGroupEventToStudents_when_published() throws Exception {
        as(curator, "CURATOR", post("/api/calendar/events"), event("GROUP", group))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.scope").value("GROUP"));

        as(boris, "STUDENT", get("/api/calendar?from=2026-05-01&to=2026-05-31"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].title").value("Встреча с куратором"))
                .andExpect(jsonPath("$[0].itemType").value("EVENT"));
    }

    @Test
    void should_return403_when_studentPublishesGroupEvent() throws Exception {
        as(anna, "STUDENT", post("/api/calendar/events"), event("GROUP", group)).andExpect(status().isForbidden());
    }

    @Test
    void should_return400_when_groupEventHasNoGroupId() throws Exception {
        as(anna, "STUDENT", post("/api/calendar/events"), event("GROUP", null)).andExpect(status().isBadRequest());
    }

    @Test
    void should_keepPersonalEventPrivateAndDeletable_when_studentCreatesIt() throws Exception {
        String body = as(anna, "STUDENT", post("/api/calendar/events"), event("PERSONAL", null))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        long id = ((Number) JsonPath.read(body, "$.id")).longValue();

        as(boris, "STUDENT", get("/api/calendar?from=2026-05-01&to=2026-05-31"), null)
                .andExpect(jsonPath("$", hasSize(0)));
        as(boris, "STUDENT", delete("/api/calendar/events/" + id), null).andExpect(status().isForbidden());
        as(anna, "STUDENT", delete("/api/calendar/events/" + id), null).andExpect(status().isNoContent());
    }

    @Test
    void should_return400_when_periodTooLong() throws Exception {
        as(anna, "STUDENT", get("/api/calendar?from=2026-01-01&to=2026-12-31"), null)
                .andExpect(status().isBadRequest());
    }

    // --- GET /api/calendar/export.ics ------------------------------------------------------------------------------

    @Test
    void should_downloadIcsWithLessonsAndEvents_when_studentExportsPeriod() throws Exception {
        long teacher = id("insert into users (role, email, password_hash, full_name, department) "
                + "values ('TEACHER', 't@flow.kg', 'x', 'Преподаватель', 'ИТ') returning id");
        long room = id("insert into rooms (code) values ('LAB-3') returning id");
        long subject = id("insert into subjects (name) values ('Базы данных') returning id");
        long course =
                id("insert into course_offerings (group_id, subject_id, teacher_id) values (%d, %d, %d) returning id"
                        .formatted(group, subject, teacher));
        long lesson = id(("insert into lessons (course_offering_id, group_id, teacher_id, room_id, lesson_type, "
                        + "starts_at, ends_at, topic) values (%d, %d, %d, %d, 'LAB_WORK', "
                        + "'2026-05-20T03:00:00Z', '2026-05-20T04:30:00Z', 'Нормализация, 3НФ') returning id")
                .formatted(course, group, teacher, room));
        as(curator, "CURATOR", post("/api/calendar/events"), event("GROUP", group))
                .andExpect(status().isCreated());

        MvcResult result = as(anna, "STUDENT", get("/api/calendar/export.ics?from=2026-05-01&to=2026-05-31"), null)
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "text/calendar;charset=UTF-8"))
                .andExpect(header().string("Content-Disposition", "attachment; filename=\"flow-schedule.ics\""))
                .andExpect(header().string("Cache-Control", "no-store"))
                .andReturn();
        String ics = result.getResponse().getContentAsString(StandardCharsets.UTF_8);

        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\nVERSION:2.0\r\n").endsWith("END:VCALENDAR\r\n");
        assertThat(ics.split("BEGIN:VEVENT", -1)).hasSize(3); // the lesson and the group event
        // Long lines are folded at 75 octets (RFC 5545 3.1): compare the unfolded text.
        assertThat(ics.replace("\r\n ", ""))
                .contains("UID:lesson-" + lesson + "@flow\r\n")
                .contains("DTSTART:20260520T030000Z\r\n")
                .contains("DTEND:20260520T043000Z\r\n")
                .contains("SUMMARY:Базы данных (Лабораторная работа)\r\n")
                .contains("LOCATION:Ауд. LAB-3\r\n")
                // The newline and the comma of the topic are escaped (RFC 5545 3.3.11).
                .contains("DESCRIPTION:Лабораторная работа\\nТема: Нормализация\\, 3НФ\r\n")
                .contains("SUMMARY:Встреча с куратором\r\n");
    }

    @Test
    void should_returnEmptyCalendar_when_nothingInDefaultRange() throws Exception {
        String ics = as(boris, "STUDENT", get("/api/calendar/export.ics"), null)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(ics).contains("BEGIN:VCALENDAR").contains("END:VCALENDAR").doesNotContain("BEGIN:VEVENT");
    }

    @Test
    void should_keepOtherUsersPersonalEventsOut_when_exported() throws Exception {
        as(anna, "STUDENT", post("/api/calendar/events"), event("PERSONAL", null))
                .andExpect(status().isCreated());

        String ics = as(boris, "STUDENT", get("/api/calendar/export.ics?from=2026-05-01&to=2026-05-31"), null)
                .andReturn()
                .getResponse()
                .getContentAsString(StandardCharsets.UTF_8);

        assertThat(ics).doesNotContain("VEVENT");
    }

    @Test
    void should_return400AsProblem_when_exportRangeTooLong() throws Exception {
        as(anna, "STUDENT", get("/api/calendar/export.ics?from=2026-01-01&to=2026-12-31"), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Период экспорта: от 1 до 92 дней, from <= to"));
    }

    @Test
    void should_return401_when_exportWithoutToken() throws Exception {
        mvc.perform(get("/api/calendar/export.ics")).andExpect(status().isUnauthorized());
    }

    private static String event(String scope, Long groupId) {
        return """
                {"scope": "%s", "title": "Встреча с куратором", "startsAt": "2026-05-12T16:00:00+06:00",
                 "endsAt": "2026-05-12T17:00:00+06:00", "groupId": %s}
                """.formatted(scope, groupId);
    }

    private ResultActions as(long userId, String role, MockHttpServletRequestBuilder request, String json)
            throws Exception {
        request.header("Authorization", TestTokens.bearer(encoder, properties, userId, role));
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
