package app.flow.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * SPA fallback: the React router owns paths like {@code /tasks}. A direct visit or a page refresh on such a path
 * must return {@code index.html}, not 404. Every GET without a dot in the path, outside the API, the OpenAPI document
 * and Swagger UI, is forwarded to {@code /index.html}; static files (they contain a dot) pass through untouched.
 *
 * <p>A filter rather than a catch-all controller: a controller on {@code /**} would win over the static resource
 * handler and swallow {@code /assets/app.js} as well.
 */
@Component
class SpaFallbackFilter extends OncePerRequestFilter {

    static final String INDEX = "/index.html";
    private static final List<String> SERVER_PREFIXES =
            List.of("/api/", "/api", "/v3/api-docs", "/swagger-ui", "/error", "/actuator");

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI().substring(request.getContextPath().length());
        return !"GET".equals(request.getMethod())
                || path.contains(".")
                || SERVER_PREFIXES.stream().anyMatch(path::startsWith);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        request.getRequestDispatcher(INDEX).forward(request, response);
    }
}
