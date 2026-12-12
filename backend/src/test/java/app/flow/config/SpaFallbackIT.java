package app.flow.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.web.servlet.MockMvc;

/** The fallback inside the real filter chain, next to Spring Security and the API. */
@IntegrationTest
class SpaFallbackIT {

    private final MockMvc mvc;

    @Autowired
    SpaFallbackIT(MockMvc mvc) {
        this.mvc = mvc;
    }

    @Test
    void should_serveIndexWithoutToken_when_clientRouteRefreshed() throws Exception {
        mvc.perform(get("/tasks/42")).andExpect(status().isOk()).andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void should_keepApiProtected_when_unknownApiPathRequested() throws Exception {
        mvc.perform(get("/api/does-not-exist")).andExpect(status().isUnauthorized());
    }

    @Test
    void should_keepOpenApiDocument_when_requested() throws Exception {
        mvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }
}
