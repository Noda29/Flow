package app.flow.feed.api;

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
class FeedApiIT {

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long anna;
    private long boris;
    private long vera;

    @Autowired
    FeedApiIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        long other = id("insert into study_groups (code) values ('D-23-1') returning id");
        anna = student("anna@flow.kg", "Анна", group);
        boris = student("boris@flow.kg", "Борис", group);
        vera = student("vera@flow.kg", "Вера", other);
    }

    @Test
    void should_showFollowedAuthorsAndOwnPosts_when_feedIsFollowing() throws Exception {
        publish(boris, "Пост Бориса");
        publish(vera, "Пост Веры");
        publish(anna, "Пост Анны");

        as(anna, get("/api/feed"), null)
                .andExpect(jsonPath("$.items", hasSize(1)))
                .andExpect(jsonPath("$.items[0].body").value("Пост Анны"));

        as(anna, post("/api/feed/authors/" + boris + "/follow"), null).andExpect(status().isNoContent());
        as(anna, get("/api/feed?scope=FOLLOWING"), null)
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[1].authorName").value("Борис"));
        as(anna, get("/api/feed?scope=ALL"), null).andExpect(jsonPath("$.total").value(3));
    }

    @Test
    void should_countLikeOnce_when_likedTwice() throws Exception {
        long post = publish(boris, "Лайкни меня");

        as(anna, post("/api/feed/posts/" + post + "/like"), null).andExpect(status().isNoContent());
        as(anna, post("/api/feed/posts/" + post + "/like"), null).andExpect(status().isNoContent());

        as(anna, get("/api/feed?scope=ALL"), null)
                .andExpect(jsonPath("$.items[0].likes").value(1))
                .andExpect(jsonPath("$.items[0].likedByMe").value(true));
        as(boris, get("/api/feed?scope=ALL"), null)
                .andExpect(jsonPath("$.items[0].likedByMe").value(false));

        as(anna, delete("/api/feed/posts/" + post + "/like"), null);
        as(anna, get("/api/feed?scope=ALL"), null)
                .andExpect(jsonPath("$.items[0].likes").value(0));
    }

    @Test
    void should_rejectInvalidActions_when_likingMissingPostOrFollowingSelf() throws Exception {
        as(anna, post("/api/feed/posts/999999/like"), null).andExpect(status().isNotFound());
        as(anna, post("/api/feed/authors/" + anna + "/follow"), null).andExpect(status().isBadRequest());
        long post = publish(boris, "Мой пост");
        as(anna, delete("/api/feed/posts/" + post), null).andExpect(status().isForbidden());
    }

    @Test
    void should_recommendClassmatesAndPopularAuthors_when_asked() throws Exception {
        publish(boris, "Пишу");
        long popular = publish(vera, "Популярное");
        as(anna, post("/api/feed/posts/" + popular + "/like"), null);
        as(boris, post("/api/feed/posts/" + popular + "/like"), null);

        as(anna, get("/api/feed/recommendations?mode=SAME_GROUP"), null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].fullName").value("Борис"));
        as(anna, get("/api/feed/recommendations?mode=POPULAR"), null)
                .andExpect(jsonPath("$[0].fullName").value("Вера"))
                .andExpect(jsonPath("$[0].score").value(2));
    }

    @Test
    void should_addListAndCountComments_when_commenting() throws Exception {
        long post = publish(boris, "Пост");

        as(anna, post("/api/feed/posts/" + post + "/comments"), "{\"text\": \"Первый\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorName").value("Анна"));
        as(boris, post("/api/feed/posts/" + post + "/comments"), "{\"text\": \"Второй\"}")
                .andExpect(status().isCreated());

        as(anna, get("/api/feed/posts/" + post + "/comments"), null)
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.items[0].body").value("Первый"))
                .andExpect(jsonPath("$.items[1].authorName").value("Борис"));
        as(anna, get("/api/feed?scope=ALL"), null)
                .andExpect(jsonPath("$.items[0].comments").value(2));
    }

    @Test
    void should_rejectBadComments_when_postMissingOrTextInvalid() throws Exception {
        long post = publish(boris, "Пост");

        as(anna, post("/api/feed/posts/999999/comments"), "{\"text\": \"a\"}").andExpect(status().isNotFound());
        as(anna, get("/api/feed/posts/999999/comments"), null).andExpect(status().isNotFound());
        as(anna, post("/api/feed/posts/" + post + "/comments"), "{\"text\": \"  \"}")
                .andExpect(status().isBadRequest());
        as(anna, post("/api/feed/posts/" + post + "/comments"), "{\"text\": \"" + "x".repeat(1001) + "\"}")
                .andExpect(status().isBadRequest());
    }

    @Test
    void should_limitCommentDeletion_when_notAuthorOfCommentOrPost() throws Exception {
        long post = publish(boris, "Пост Бориса");
        long byAnna = comment(anna, post);
        long byAnna2 = comment(anna, post);

        as(vera, delete("/api/feed/comments/" + byAnna), null).andExpect(status().isForbidden());
        as(anna, delete("/api/feed/comments/" + byAnna), null).andExpect(status().isNoContent());
        as(boris, delete("/api/feed/comments/" + byAnna2), null).andExpect(status().isNoContent());
        as(anna, delete("/api/feed/comments/" + byAnna), null).andExpect(status().isNotFound());
        as(anna, get("/api/feed/posts/" + post + "/comments"), null)
                .andExpect(jsonPath("$.total").value(0));
    }

    private long comment(long author, long post) throws Exception {
        String response = as(author, post("/api/feed/posts/" + post + "/comments"), "{\"text\": \"Коммент\"}")
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    private long publish(long author, String body) throws Exception {
        String response = as(author, post("/api/feed/posts"), "{\"body\": \"%s\"}".formatted(body))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(response, "$.id")).longValue();
    }

    private ResultActions as(long userId, MockHttpServletRequestBuilder request, String json) throws Exception {
        request.header("Authorization", TestTokens.bearer(encoder, properties, userId, "STUDENT"));
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    private long student(String email, String name, long group) {
        return jdbc.sql("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values ('STUDENT', :e, 'x', :n, :g) returning id")
                .param("e", email)
                .param("n", name)
                .param("g", group)
                .query(Long.class)
                .single();
    }

    private long id(String sql) {
        return jdbc.sql(sql).query(Long.class).single();
    }
}
