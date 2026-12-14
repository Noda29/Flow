package app.flow.tasks.api;

import app.flow.tasks.api.TaskDtos.GradingPolicyRequest;
import app.flow.tasks.api.TaskDtos.GradingPolicyResponse;
import app.flow.tasks.api.TaskDtos.StudentGradeResponse;
import app.flow.tasks.application.GradingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/courses/{courseId}")
@Tag(name = "Grades", description = "Оценивание курса: стратегия и итоговые результаты")
class GradingController {

    private final GradingService service;

    GradingController(GradingService service) {
        this.service = service;
    }

    @GetMapping("/grading-policy")
    @Operation(summary = "Как оценивается курс (преподаватель курса и его студенты). По умолчанию WEIGHTED")
    GradingPolicyResponse policy(@AuthenticationPrincipal Jwt jwt, @PathVariable Long courseId) {
        return GradingPolicyResponse.from(service.policy(userId(jwt), courseId));
    }

    @PutMapping("/grading-policy")
    @Operation(summary = "Выбрать стратегию оценивания: SIMPLE, WEIGHTED или BEST_N с bestN (преподаватель курса)")
    GradingPolicyResponse changePolicy(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long courseId,
            @Valid @RequestBody GradingPolicyRequest request) {
        return GradingPolicyResponse.from(
                service.changePolicy(userId(jwt), courseId, request.method(), request.bestN()));
    }

    @GetMapping("/grades")
    @Operation(
            summary =
                    "Итоговые результаты всех студентов группы (преподаватель курса или куратор группы, только чтение)")
    List<StudentGradeResponse> grades(@AuthenticationPrincipal Jwt jwt, @PathVariable Long courseId) {
        return service.courseGrades(userId(jwt), courseId).stream()
                .map(StudentGradeResponse::from)
                .toList();
    }

    @GetMapping("/grades/my")
    @Operation(summary = "Свой итоговый результат по курсу (студент)")
    StudentGradeResponse myGrade(@AuthenticationPrincipal Jwt jwt, @PathVariable Long courseId) {
        return StudentGradeResponse.from(service.myGrade(userId(jwt), courseId));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
