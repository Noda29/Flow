package app.flow.tasks.api;

import app.flow.shared.api.PageResponse;
import app.flow.tasks.api.TaskDtos.AdvanceRequest;
import app.flow.tasks.api.TaskDtos.AuthoredTaskResponse;
import app.flow.tasks.api.TaskDtos.CreateCourseTaskRequest;
import app.flow.tasks.api.TaskDtos.CreatePersonalTaskRequest;
import app.flow.tasks.api.TaskDtos.ScoreRequest;
import app.flow.tasks.api.TaskDtos.StudentTaskResponse;
import app.flow.tasks.api.TaskDtos.TaskDetailsResponse;
import app.flow.tasks.application.TaskQueryService;
import app.flow.tasks.application.TaskService;
import app.flow.tasks.domain.Submission;
import app.flow.tasks.domain.TaskKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Tasks of the current user. Who may do what is decided by the services; commands return the updated task. */
@RestController
@RequestMapping("/api/tasks")
@Tag(name = "Tasks", description = "Задачи: личные, от преподавателя, групповые")
class TaskController {

    private final TaskService commands;
    private final TaskQueryService queries;

    TaskController(TaskService commands, TaskQueryService queries) {
        this.commands = commands;
        this.queries = queries;
    }

    // --- reading --------------------------------------------------------------------------------------------------

    @GetMapping("/my")
    @Operation(
            summary = "Мои задачи (студент)",
            description = "Сначала ближайший дедлайн, без дедлайна в конце. kind можно повторять; "
                    + "done=true: выполненные, done=false: невыполненные, без done: все.")
    PageResponse<StudentTaskResponse> my(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Фильтр по видам задач") @RequestParam(required = false) List<TaskKind> kind,
            @RequestParam(required = false) Boolean done,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(queries.myTasks(userId(jwt), kind, done, page, size), StudentTaskResponse::from);
    }

    @GetMapping("/authored")
    @Operation(summary = "Задачи, созданные текущим пользователем, с прогрессом сдачи")
    PageResponse<AuthoredTaskResponse> authored(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(queries.authoredTasks(userId(jwt), page, size), AuthoredTaskResponse::from);
    }

    @GetMapping("/{taskId}")
    @Operation(summary = "Задача целиком (автору или исполнителю; чужие оценки студенту не видны)")
    TaskDetailsResponse details(@AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId) {
        return details(userId(jwt), taskId);
    }

    // --- creation -------------------------------------------------------------------------------------------------

    @PostMapping("/personal")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать личную задачу (студент)")
    TaskDetailsResponse createPersonal(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreatePersonalTaskRequest request) {
        Long userId = userId(jwt);
        return details(userId, commands.createPersonal(userId, request.toCommand()));
    }

    @PostMapping("/teacher")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Создать задачу от преподавателя для студентов курса",
            description = "Без studentIds назначается вся группа курса. lessonId: оцениваемое занятие этого курса.")
    TaskDetailsResponse createTeacherTask(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateCourseTaskRequest request) {
        return createCourseTask(userId(jwt), TaskKind.TEACHER, request);
    }

    @PostMapping("/group")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Создать групповую задачу (команда от 2 студентов курса)")
    TaskDetailsResponse createGroupTask(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateCourseTaskRequest request) {
        return createCourseTask(userId(jwt), TaskKind.GROUP, request);
    }

    // --- status and score -----------------------------------------------------------------------------------------

    @PostMapping("/{taskId}/advance")
    @Operation(
            summary = "Студент: взять в работу, затем сдать на проверку (личную задачу: завершить)",
            description = "При сдаче на проверку можно приложить ссылку на работу и комментарий (тело запроса "
                    + "необязательно). На других шагах ссылка и комментарий не принимаются: ответ 400.")
    TaskDetailsResponse advance(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long taskId,
            @Valid @RequestBody(required = false) AdvanceRequest request) {
        Long userId = userId(jwt);
        commands.advance(userId, taskId, request == null ? Submission.NONE : request.toSubmission());
        return details(userId, taskId);
    }

    @PostMapping("/{taskId}/assignments/{studentId}/accept")
    @Operation(summary = "Автор: принять сданную работу")
    TaskDetailsResponse accept(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId, @PathVariable Long studentId) {
        Long userId = userId(jwt);
        commands.accept(userId, taskId, studentId);
        return details(userId, taskId);
    }

    @PostMapping("/{taskId}/assignments/{studentId}/send-back")
    @Operation(summary = "Автор: вернуть сданную работу на доработку")
    TaskDetailsResponse sendBack(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long taskId, @PathVariable Long studentId) {
        Long userId = userId(jwt);
        commands.sendBack(userId, taskId, studentId);
        return details(userId, taskId);
    }

    @PutMapping("/{taskId}/assignments/{studentId}/score")
    @Operation(summary = "Автор: оценить принятую работу (повторный вызов исправляет оценку)")
    TaskDetailsResponse score(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long taskId,
            @PathVariable Long studentId,
            @Valid @RequestBody ScoreRequest request) {
        Long userId = userId(jwt);
        commands.grade(userId, taskId, studentId, request.score());
        return details(userId, taskId);
    }

    private TaskDetailsResponse createCourseTask(Long userId, TaskKind kind, CreateCourseTaskRequest request) {
        return details(userId, commands.createCourseTask(userId, kind, request.toCommand()));
    }

    private TaskDetailsResponse details(Long userId, Long taskId) {
        return TaskDetailsResponse.from(queries.details(userId, taskId));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
