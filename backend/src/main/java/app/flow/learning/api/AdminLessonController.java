package app.flow.learning.api;

import app.flow.learning.api.LearningDtos.CreateLessonRequest;
import app.flow.learning.api.LearningDtos.LessonResponse;
import app.flow.learning.api.LearningDtos.RescheduleLessonRequest;
import app.flow.learning.application.CreateLessonCommand;
import app.flow.learning.application.LessonAdminService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/lessons")
@Tag(name = "Admin: lessons", description = "Редактирование расписания (только ADMIN)")
class AdminLessonController {

    private final LessonAdminService service;

    AdminLessonController(LessonAdminService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createLesson",
            summary = "Добавить занятие; 409, если аудитория, группа или преподаватель заняты")
    LessonResponse create(@Valid @RequestBody CreateLessonRequest request) {
        return LessonResponse.from(service.create(new CreateLessonCommand(
                request.courseId(),
                request.roomId(),
                request.type(),
                request.startsAt().toInstant(),
                request.endsAt().toInstant(),
                request.topic())));
    }

    @PutMapping("/{lessonId}/schedule")
    @Operation(summary = "Перенести занятие по времени и/или в другую аудиторию")
    LessonResponse reschedule(@PathVariable Long lessonId, @Valid @RequestBody RescheduleLessonRequest request) {
        return LessonResponse.from(service.reschedule(
                lessonId, request.startsAt().toInstant(), request.endsAt().toInstant(), request.roomId()));
    }

    @DeleteMapping("/{lessonId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteLesson", summary = "Удалить занятие")
    void delete(@PathVariable Long lessonId) {
        service.delete(lessonId);
    }
}
