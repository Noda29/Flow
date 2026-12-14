package app.flow.community.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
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
class CommunityApiIT {

    private final MockMvc mvc;
    private final JdbcClient jdbc;
    private final JwtEncoder encoder;
    private final JwtProperties properties;

    private long anna;
    private long boris;
    private long curator;
    private long outsider;

    @Autowired
    CommunityApiIT(MockMvc mvc, JdbcClient jdbc, JwtEncoder encoder, JwtProperties properties) {
        this.mvc = mvc;
        this.jdbc = jdbc;
        this.encoder = encoder;
        this.properties = properties;
    }

    @BeforeEach
    void seed() {
        long group = id("insert into study_groups (code) values ('D-23-2') returning id");
        long other = id("insert into study_groups (code) values ('D-23-1') returning id");
        anna = user("STUDENT", "anna@flow.kg", "Анна", group);
        boris = user("STUDENT", "boris@flow.kg", "Борис", group);
        outsider = user("STUDENT", "vera@flow.kg", "Вера", other);
        curator = user("CURATOR", "c@flow.kg", "Куратор", null);
        jdbc.sql("update study_groups set curator_id = :c where id = :g")
                .param("c", curator)
                .param("g", group)
                .update();
    }

    @Test
    void should_shareGroupChatWithGroupAndCurator_when_messagesSent() throws Exception {
        long chat = groupChatOf(anna);

        long first = messageId(as(anna, post("/api/community/chats/" + chat + "/messages"), "{\"body\": \"Привет\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.authorName").value("Анна")));
        as(curator, post("/api/community/chats/" + chat + "/messages"), "{\"body\": \"тест завтра\"}")
                .andExpect(status().isCreated());

        as(boris, get("/api/community/chats"), null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].id").value(chat))
                .andExpect(jsonPath("$[0].title").value("D-23-2"))
                .andExpect(jsonPath("$[0].lastMessage").value("тест завтра"));
        as(boris, get("/api/community/chats/" + chat + "/messages?after=" + first), null)
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].body").value("тест завтра"));
    }

    @Test
    void should_hideGroupChat_when_userIsNotInGroup() throws Exception {
        long chat = groupChatOf(anna);

        as(outsider, get("/api/community/chats/" + chat + "/messages"), null).andExpect(status().isNotFound());
        as(outsider, post("/api/community/chats/" + chat + "/messages"), "{\"body\": \"x\"}")
                .andExpect(status().isNotFound());
    }

    @Test
    void should_reuseDirectChat_when_openedFromEitherSide() throws Exception {
        long fromAnna = directWith(anna, outsider);
        long fromVera = directWith(outsider, anna);

        assertThat(fromVera).isEqualTo(fromAnna);
        as(outsider, post("/api/community/chats/" + fromAnna + "/messages"), "{\"body\": \"Привет, Анна\"}");
        as(anna, get("/api/community/chats"), null)
                .andExpect(jsonPath("$[0].title").value("Вера"));
        as(boris, get("/api/community/chats/" + fromAnna + "/messages"), null).andExpect(status().isNotFound());
    }

    @Test
    void should_return400_when_openingChatWithYourself() throws Exception {
        as(anna, post("/api/community/chats/direct"), "{\"userId\": %d}".formatted(anna))
                .andExpect(status().isBadRequest());
    }

    @Test
    void should_countOnlyOthersMessagesAsUnread_andClearWhenChatOpened() throws Exception {
        long chat = groupChatOf(anna);
        send(boris, chat, "раз");
        send(curator, chat, "два");
        send(anna, chat, "мои не считаются");

        as(anna, get("/api/community/chats"), null)
                .andExpect(jsonPath("$[0].unread").value(2));
        as(boris, get("/api/community/chats"), null)
                .andExpect(jsonPath("$[0].unread").value(2));

        as(anna, get("/api/community/chats/" + chat + "/messages"), null).andExpect(jsonPath("$", hasSize(3)));
        as(anna, get("/api/community/chats"), null)
                .andExpect(jsonPath("$[0].unread").value(0));
        as(boris, get("/api/community/chats"), null)
                .andExpect(jsonPath("$[0].unread").value(2));

        send(boris, chat, "три");
        as(anna, get("/api/community/chats"), null)
                .andExpect(jsonPath("$[0].unread").value(1));
    }

    @Test
    void should_countEverythingAsUnread_when_userHasNoMarkerYet() throws Exception {
        long chat = groupChatOf(anna);
        send(boris, chat, "раз");
        send(boris, chat, "два");

        as(anna, get("/api/community/chats"), null)
                .andExpect(jsonPath("$[0].unread").value(2));
    }

    @Test
    void should_keepUnreadPerChat_when_userHasGroupAndDirectChats() throws Exception {
        long group = groupChatOf(anna);
        long direct = directWith(anna, boris);
        send(boris, direct, "лично");
        send(boris, group, "всем");
        send(boris, group, "всем ещё");

        as(anna, get("/api/community/chats/" + group + "/messages"), null).andExpect(status().isOk());

        as(anna, get("/api/community/chats"), null)
                .andExpect(jsonPath("$[?(@.id == %d)].unread".formatted(group)).value(0))
                .andExpect(jsonPath("$[?(@.id == %d)].unread".formatted(direct)).value(1));
    }

    @Test
    void should_notMarkRead_when_nonMemberFetchesMessages() throws Exception {
        long chat = groupChatOf(anna);
        send(boris, chat, "привет");

        as(outsider, get("/api/community/chats/" + chat + "/messages"), null).andExpect(status().isNotFound());

        Integer markers = jdbc.sql("select count(*) from chat_read_markers where user_id = :u and chat_id = :c")
                .param("u", outsider)
                .param("c", chat)
                .query(Integer.class)
                .single();
        assertThat(markers).isZero();
    }

    private void send(long user, long chat, String body) throws Exception {
        as(user, post("/api/community/chats/" + chat + "/messages"), "{\"body\": \"%s\"}".formatted(body))
                .andExpect(status().isCreated());
    }

    private long groupChatOf(long user) throws Exception {
        String body = as(user, get("/api/community/chats"), null)
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(body, "$[0].id")).longValue();
    }

    private long directWith(long user, long other) throws Exception {
        String body = as(user, post("/api/community/chats/direct"), "{\"userId\": %d}".formatted(other))
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(body, "$.chatId")).longValue();
    }

    private static long messageId(ResultActions result) throws Exception {
        return ((Number) JsonPath.read(result.andReturn().getResponse().getContentAsString(), "$.id")).longValue();
    }

    private ResultActions as(long userId, MockHttpServletRequestBuilder request, String json) throws Exception {
        String role = jdbc.sql("select role from users where id = :id")
                .param("id", userId)
                .query(String.class)
                .single();
        request.header("Authorization", TestTokens.bearer(encoder, properties, userId, role));
        if (json != null) {
            request.contentType(MediaType.APPLICATION_JSON).content(json);
        }
        return mvc.perform(request);
    }

    private long user(String role, String email, String name, Long group) {
        return jdbc.sql("insert into users (role, email, password_hash, full_name, group_id) "
                        + "values (:r, :e, 'x', :n, :g) returning id")
                .param("r", role)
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
