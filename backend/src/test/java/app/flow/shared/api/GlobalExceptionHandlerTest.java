package app.flow.shared.api;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.flow.shared.error.AuthenticationFailedException;
import app.flow.shared.error.ConflictException;
import app.flow.shared.error.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/** Exception → HTTP mapping, checked through MockMvc against a throwaway controller (no application context). */
class GlobalExceptionHandlerTest {

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ThrowingController())
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @Test
    void should_return404Problem_when_notFound() throws Exception {
        expectProblem(get("/not-found"), 404, "Не найдено")
                .andExpect(jsonPath("$.detail").value("нет такого"));
    }

    @Test
    void should_return409Problem_when_conflict() throws Exception {
        expectProblem(get("/conflict"), 409, "Конфликт")
                .andExpect(jsonPath("$.detail").value("занято"));
    }

    @Test
    void should_return409WithoutSqlDetails_when_databaseConstraintViolated() throws Exception {
        expectProblem(get("/integrity"), 409, "Конфликт")
                .andExpect(jsonPath("$.detail", not(containsString("ux_users_email_lower"))));
    }

    @Test
    void should_return400Problem_when_domainInvariantViolated() throws Exception {
        expectProblem(get("/illegal"), 400, "Некорректные данные")
                .andExpect(jsonPath("$.detail").value("fullName must not be blank"));
    }

    @Test
    void should_return401Problem_when_authenticationFailed() throws Exception {
        expectProblem(get("/auth-failed"), 401, "Не удалось войти");
    }

    @Test
    void should_return500WithoutInternals_when_unexpectedError() throws Exception {
        expectProblem(get("/boom"), 500, "Внутренняя ошибка")
                .andExpect(jsonPath("$.detail", not(containsString("secret internal state"))));
    }

    @Test
    void should_listInvalidFields_when_bodyFailsValidation() throws Exception {
        expectProblem(post("/validate").contentType(MediaType.APPLICATION_JSON).content("""
                                {"email": "not-an-email", "name": ""}
                                """), 400, "Ошибка валидации")
                .andExpect(jsonPath("$.errors.email").exists())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    private ResultActions expectProblem(
            org.springframework.test.web.servlet.RequestBuilder request, int status, String title) throws Exception {
        return mvc.perform(request)
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.title").value(title));
    }

    record Form(@Email @NotBlank String email, @NotBlank String name) {}

    @RestController
    static class ThrowingController {

        @GetMapping("/not-found")
        void notFound() {
            throw new NotFoundException("нет такого");
        }

        @GetMapping("/conflict")
        void conflict() {
            throw new ConflictException("занято");
        }

        @GetMapping("/integrity")
        void integrity() {
            throw new DataIntegrityViolationException("duplicate key value violates ux_users_email_lower");
        }

        @GetMapping("/illegal")
        void illegal() {
            throw new IllegalArgumentException("fullName must not be blank");
        }

        @GetMapping("/auth-failed")
        void authFailed() {
            throw new AuthenticationFailedException("Неверный логин или пароль");
        }

        @GetMapping("/boom")
        void boom() {
            throw new IllegalStateException("secret internal state");
        }

        @PostMapping("/validate")
        void validate(@Valid @RequestBody Form form) {}
    }
}
