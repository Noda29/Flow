package app.flow.notes.api;

import app.flow.notes.application.NoteService;
import app.flow.notes.application.NoteView;
import app.flow.notes.domain.NoteSummary;
import app.flow.shared.api.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/notes")
@Tag(name = "Notes", description = "Личные заметки")
class NoteController {

    private final NoteService service;

    NoteController(NoteService service) {
        this.service = service;
    }

    record NoteRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 20000) String content,
            Long courseId,
            Boolean pinned,
            @Size(max = 5) List<@NotBlank @Size(max = 30) String> tags) {}

    record NoteResponse(
            Long id,
            String title,
            String content,
            Long courseId,
            boolean pinned,
            List<String> tags,
            Instant createdAt) {
        static NoteResponse from(NoteView v) {
            return new NoteResponse(v.id(), v.title(), v.content(), v.courseId(), v.pinned(), v.tags(), v.createdAt());
        }
    }

    record NoteSummaryResponse(
            Long id,
            String title,
            String preview,
            Long courseId,
            boolean pinned,
            List<String> tags,
            Instant updatedAt) {
        static NoteSummaryResponse from(NoteSummary s) {
            return new NoteSummaryResponse(
                    s.id(), s.title(), s.preview(), s.courseId(), s.pinned(), s.tags(), s.updatedAt());
        }
    }

    @GetMapping
    @Operation(
            operationId = "notes",
            summary =
                    "Мои заметки: закреплённые сверху, затем недавно изменённые; q ищет подстроку в названии и тексте, tag фильтрует по тегу")
    PageResponse<NoteSummaryResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(required = false) @Size(max = 30) String tag,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.list(userId(jwt), q, tag, page, size), NoteSummaryResponse::from);
    }

    @GetMapping("/{noteId}")
    @Operation(operationId = "getNote", summary = "Своя заметка целиком (404, если заметка чужая)")
    NoteResponse get(@AuthenticationPrincipal Jwt jwt, @PathVariable Long noteId) {
        return NoteResponse.from(service.get(userId(jwt), noteId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createNote", summary = "Создать заметку; courseId только свой курс (иначе 403)")
    NoteResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody NoteRequest r) {
        return NoteResponse.from(service.create(
                userId(jwt), r.title(), r.content(), r.courseId(), Boolean.TRUE.equals(r.pinned()), r.tags()));
    }

    @PutMapping("/{noteId}")
    @Operation(operationId = "updateNote", summary = "Изменить свою заметку (полная замена)")
    NoteResponse update(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long noteId, @Valid @RequestBody NoteRequest r) {
        return NoteResponse.from(service.update(
                userId(jwt), noteId, r.title(), r.content(), r.courseId(), Boolean.TRUE.equals(r.pinned()), r.tags()));
    }

    @DeleteMapping("/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteNote", summary = "Удалить свою заметку")
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long noteId) {
        service.delete(userId(jwt), noteId);
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
