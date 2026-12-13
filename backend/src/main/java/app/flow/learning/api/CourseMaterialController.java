package app.flow.learning.api;

import app.flow.learning.api.LearningDtos.CreateMaterialRequest;
import app.flow.learning.api.LearningDtos.MaterialResponse;
import app.flow.learning.application.CourseMaterialService;
import app.flow.learning.application.CreateMaterialCommand;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** "Материалы" tab of a course. Access rules live in the service (CourseAccessGuard), not here. */
@RestController
@RequestMapping("/api/courses/{courseId}/materials")
@Tag(name = "Course materials", description = "Материалы курса: файлы и ссылки")
class CourseMaterialController {

    private final CourseMaterialService service;

    CourseMaterialController(CourseMaterialService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            operationId = "courseMaterials",
            summary = "Материалы курса, новые сначала",
            description =
                    "Студент группы, преподаватель курса, куратор группы или админ; иначе 403. 404, если курса нет.")
    List<MaterialResponse> list(@AuthenticationPrincipal Jwt jwt, @PathVariable Long courseId) {
        return service.list(userId(jwt), courseId).stream()
                .map(MaterialResponse::from)
                .toList();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createCourseMaterial",
            summary = "Добавить материал (только преподаватель курса)",
            description = "Файл или ссылка хранятся как URL (http/https); lessonId должен быть занятием этого курса.")
    MaterialResponse create(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @Valid @RequestBody CreateMaterialRequest request) {
        CreateMaterialCommand command =
                new CreateMaterialCommand(request.title(), request.kind(), request.url(), request.lessonId());
        return MaterialResponse.from(service.create(userId(jwt), courseId, command));
    }

    @DeleteMapping("/{materialId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteCourseMaterial", summary = "Удалить материал курса (только преподаватель курса)")
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long courseId, @PathVariable Long materialId) {
        service.delete(userId(jwt), courseId, materialId);
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
