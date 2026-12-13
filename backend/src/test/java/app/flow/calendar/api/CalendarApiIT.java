package app.flow.calendar.api;

import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
