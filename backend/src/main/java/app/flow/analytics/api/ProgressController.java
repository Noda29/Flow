package app.flow.analytics.api;

import app.flow.analytics.application.ProgressService;
import app.flow.analytics.application.WeekLoadView;
import app.flow.analytics.domain.CourseProgress;
import app.flow.analytics.domain.DayLoad;
import app.flow.analytics.domain.MonthProgress;
import app.flow.analytics.domain.WeekTrend;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** «Прогресс» of the current student. Dates are local to the college time zone; weeks start on Monday. */
@RestController
@RequestMapping("/api/progress")
@Tag(name = "Progress", description = "Аналитика успеваемости студента")
class ProgressController {

    private final ProgressService service;

    ProgressController(ProgressService service) {
        this.service = service;
    }

    record MonthProgressResponse(String month, int done, int total, int percent) {
        static MonthProgressResponse from(MonthProgress p) {
            return new MonthProgressResponse(p.month().toString(), p.done(), p.total(), p.percent());
        }
    }

    record DayLoadResponse(LocalDate day, int due) {
        static DayLoadResponse from(DayLoad d) {
            return new DayLoadResponse(d.day(), d.due());
        }
    }

    record WeekLoadResponse(LocalDate weekStart, int total, List<DayLoadResponse> days) {
        static WeekLoadResponse from(WeekLoadView v) {
            return new WeekLoadResponse(
                    v.weekStart(),
                    v.total(),
                    v.days().stream().map(DayLoadResponse::from).toList());
        }
    }

    record WeekTrendResponse(
            LocalDate weekStart, int due, int onTime, int cumulativeOnTime, Integer changeFromPrevious) {
        static WeekTrendResponse from(WeekTrend w) {
            return new WeekTrendResponse(
                    w.weekStart(), w.due(), w.onTime(), w.cumulativeOnTime(), w.changeFromPrevious());
        }
    }

    record CourseProgressResponse(
            Long courseId,
            String subjectName,
            int total,
            int done,
            BigDecimal myScorePercent,
            BigDecimal groupScorePercent) {
        static CourseProgressResponse from(CourseProgress c) {
            return new CourseProgressResponse(
                    c.courseId(), c.subjectName(), c.total(), c.done(), c.myScorePercent(), c.groupScorePercent());
        }
    }

    @GetMapping("/month")
    @Operation(summary = "Выполнено задач за месяц (из задач с дедлайном в этом месяце)")
    MonthProgressResponse month(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Месяц yyyy-MM, по умолчанию текущий")
                    @RequestParam(required = false)
                    @DateTimeFormat(pattern = "yyyy-MM")
                    YearMonth month) {
        return MonthProgressResponse.from(service.month(userId(jwt), month));
    }

    @GetMapping("/week")
    @Operation(summary = "Нагрузка по дням недели: число дедлайнов с понедельника по воскресенье")
    WeekLoadResponse week(
            @AuthenticationPrincipal Jwt jwt,
            @Parameter(description = "Любой день недели, по умолчанию сегодня")
                    @RequestParam(required = false)
                    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                    LocalDate date) {
        return WeekLoadResponse.from(service.week(userId(jwt), date));
    }

    @GetMapping("/trend")
    @Operation(summary = "Динамика по неделям: сдано вовремя, нарастающий итог и изменение к прошлой неделе")
    List<WeekTrendResponse> trend(
            @AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "8") @Min(1) @Max(26) int weeks) {
        return service.trend(userId(jwt), weeks).stream()
                .map(WeekTrendResponse::from)
                .toList();
    }

    @GetMapping("/courses")
    @Operation(summary = "Прогресс по курсам группы: выполнено, свой процент баллов и средний по группе")
    List<CourseProgressResponse> courses(@AuthenticationPrincipal Jwt jwt) {
        return service.courses(userId(jwt)).stream()
                .map(CourseProgressResponse::from)
                .toList();
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
