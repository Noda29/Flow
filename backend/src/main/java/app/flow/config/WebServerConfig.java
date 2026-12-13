package app.flow.config;

import org.springframework.boot.web.server.MimeMappings;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.boot.web.server.servlet.ConfigurableServletWebServerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Embedded web server settings.
 *
 * <p>The PWA manifest of the React build ({@code /manifest.webmanifest}) must be served as
 * {@code application/manifest+json}. Neither the default Spring Boot MIME mappings nor Spring's {@code mime.types}
 * know the {@code webmanifest} extension, so without this mapping the file would go out as
 * {@code application/octet-stream} and browsers would not treat it as a manifest.
 */
@Configuration
public class WebServerConfig {

    static final String WEBMANIFEST_EXTENSION = "webmanifest";
    static final String WEBMANIFEST_MIME_TYPE = "application/manifest+json";

    @Bean
    WebServerFactoryCustomizer<ConfigurableServletWebServerFactory> webManifestMimeTypeCustomizer() {
        return factory -> {
            MimeMappings mappings = new MimeMappings();
            mappings.add(WEBMANIFEST_EXTENSION, WEBMANIFEST_MIME_TYPE);
            factory.addMimeMappings(mappings);
        };
    }
}
