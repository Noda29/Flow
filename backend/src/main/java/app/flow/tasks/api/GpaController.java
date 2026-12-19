package app.flow.tasks.api;

import app.flow.tasks.application.GpaView;
import app.flow.tasks.application.GradingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/grades")
@Tag(name = "Grades", description = "Оценивание курса: стратегия и итоговые результаты")
class GpaController {

    private final GradingService service;

    GpaController(GradingService service) {
        this.service = service;
    }

    record CourseGpaResponse(
            Long courseId,
            String subjectName,

            @Schema(description = "Итоговый процент по курсу; null, пока нет оценённых работ")
            BigDecimal finalPercent,

            @Schema(description = "Баллы по шкале GPA; null, пока нет оценённых работ")
            BigDecimal points) {}

    record GpaResponse(
            @Schema(description = "Средний балл (GPA); null, пока ни по одному курсу нет оценок")
            BigDecimal gpa,

            @Schema(description = "Верх шкалы, например 4.0")
            BigDecimal maxPoints,

            List<CourseGpaResponse> courses) {

        static GpaResponse from(GpaView v) {
            return new GpaResponse(
                    v.gpa(),
                    v.maxPoints(),
                    v.courses().stream()
                            .map(c ->
                                    new CourseGpaResponse(c.courseId(), c.subjectName(), c.finalPercent(), c.points()))
                            .toList());
        }
    }

    @GetMapping("/my/gpa")
    @Operation(
            operationId = "myGpa",
            summary = "Свой средний балл (GPA) по шкале 4.0 (студент)",
            description = "Итог каждого курса группы считается его стратегией оценивания и переводится в баллы: "
                    + "90–100 → 4, 80–89 → 3, 70–79 → 2, 60–69 → 1, ниже 60 → 0. Курсы без оценок не учитываются.")
    GpaResponse myGpa(@AuthenticationPrincipal Jwt jwt) {
        return GpaResponse.from(service.myGpa(Long.valueOf(jwt.getSubject())));
    }
}
