package app.flow.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class SpaFallbackFilterTest {

    private final SpaFallbackFilter filter = new SpaFallbackFilter();

    @ParameterizedTest(name = "{0} {1} -> forwarded: {2}")
    @CsvSource({
        "GET, /, true",
        "GET, /tasks, true",
        "GET, /tasks/42, true",
        "GET, /progress/courses, true",
        "GET, /assets/app.js, false",
        "GET, /favicon.ico, false",
        "GET, /manifest.webmanifest, false",
        "GET, /index.html, false",
        "GET, /api/tasks/my, false",
        "GET, /api, false",
        "GET, /v3/api-docs, false",
        "GET, /swagger-ui/index.html, false",
        "GET, /error, false",
        "GET, /actuator/health, false",
        "POST, /tasks, false"
    })
    void should_forwardOnlyClientRoutes_when_requestArrives(String method, String path, boolean forwarded)
            throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertThat(response.getForwardedUrl()).isEqualTo(forwarded ? SpaFallbackFilter.INDEX : null);
        assertThat(chain.getRequest() != null).isEqualTo(!forwarded);
    }
}
