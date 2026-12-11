package app.flow.learning.api;

import app.flow.learning.api.LearningDtos.CourseResponse;
import app.flow.learning.api.LearningDtos.LessonResponse;
import app.flow.learning.application.schedule.ScheduleService;
import app.flow.learning.application.schedule.ScheduleView;
import app.flow.learning.domain.SchedulePeriod;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Timetable for the current user; what is visible depends on the role (see ScheduleScopePolicy). */
@RestController
@RequestMapping("/api")
@Tag(name = "Schedule", description = "Расписание и предметы текущего пользователя")
class ScheduleController {

    private final ScheduleService service;

    ScheduleController(ScheduleService service) {
        this.service = service;
    }

    record ScheduleResponse(Instant from, Instant to, List<LessonResponse> lessons) {
        static ScheduleResponse from(ScheduleView view) {
            return new ScheduleResponse(
                    view.from(),
                    view.to(),
                    view.lessons().stream().map(LessonResponse::from).toList());
        }
    }

    @GetMapping("/schedule")
    @Operation(
            summary = "Расписание на день или неделю",
            description = "Студент: своя группа. Преподаватель: свои занятия. Куратор: свои группы. "
                    + "Админ: любая группа, groupId обязателен.")
    ScheduleResponse schedule(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Дата в часовом поясе колледжа, по умолчанию сегодня")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate date,
            @RequestParam(defaultValue = "DAY") SchedulePeriod period,
            @RequestParam(required = false) Long groupId) {
        return ScheduleResponse.from(service.schedule(userId(jwt), date, period, groupId));
    }

    @GetMapping("/courses/my")
    @Operation(summary = "Курсы (предметы), видимые текущему пользователю")
    List<CourseResponse> myCourses(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) Long groupId) {
        return service.courses(userId(jwt), groupId).stream()
                .map(CourseResponse::from)
                .toList();
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
