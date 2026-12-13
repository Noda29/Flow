package app.flow.config;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.TestcontainersConfiguration;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

/**
 * The PWA manifest through a real embedded Tomcat.
 *
 * <p>Not {@code @IntegrationTest}: MockMvc never reaches the embedded server, so the MIME mapping registered by
 * {@link WebServerConfig} would not be visible there. The file comes from {@code src/test/resources/static}.
 */
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Import(TestcontainersConfiguration.class)
class PwaManifestIT {

    private final HttpClient http = HttpClient.newHttpClient();
    private final int port;

    PwaManifestIT(@LocalServerPort int port) {
        this.port = port;
    }

    @Test
    void should_serveManifestAsManifestJson_when_manifestRequested() throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/manifest.webmanifest"))
                .GET()
                .build();

        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(response.headers().firstValue("Content-Type"))
                .hasValueSatisfying(type -> assertThat(type).startsWith(WebServerConfig.WEBMANIFEST_MIME_TYPE));
        assertThat(response.body()).contains("\"short_name\": \"FLOW\"");
    }
}
