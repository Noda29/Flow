package app.flow.learning.api;

import app.flow.learning.api.AttendanceDtos.CourseAttendanceResponse;
import app.flow.learning.api.AttendanceDtos.LessonAttendanceResponse;
import app.flow.learning.api.AttendanceDtos.MarkAttendanceRequest;
import app.flow.learning.api.AttendanceDtos.MyAttendanceResponse;
import app.flow.learning.application.AttendanceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** "Посещаемость" tab. Access rules live in the service (CourseAccessGuard), not here. */
@RestController
@RequestMapping("/api")
@Tag(name = "Attendance", description = "Посещаемость занятий")
class AttendanceController {

    private final AttendanceService service;

    AttendanceController(AttendanceService service) {
        this.service = service;
    }

    @GetMapping("/lessons/{lessonId}/attendance")
    @Operation(
            operationId = "lessonAttendance",
            summary = "Отметки посещаемости занятия: вся группа, status = null — не отмечен",
            description = "Преподаватель курса, куратор группы или админ; студенту и чужим 403. 404, если занятия нет.")
    LessonAttendanceResponse lesson(@AuthenticationPrincipal Jwt jwt, @PathVariable Long lessonId) {
        return LessonAttendanceResponse.from(service.lessonSheet(userId(jwt), lessonId));
    }

    @PutMapping("/lessons/{lessonId}/attendance")
    @Operation(
            operationId = "markLessonAttendance",
            summary = "Отметить или исправить посещаемость (только преподаватель курса)",
            description = "Создаёт или обновляет отметки перечисленных студентов, остальные не меняются. Повторный "
                    + "одинаковый запрос ничего не меняет. 400: занятие ещё не началось, студент не из группы "
                    + "занятия или указан дважды.")
    LessonAttendanceResponse mark(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long lessonId,
            @Valid @RequestBody MarkAttendanceRequest request) {
        return LessonAttendanceResponse.from(service.mark(userId(jwt), lessonId, request.toCommands()));
    }

    @GetMapping("/courses/{courseId}/attendance")
    @Operation(
            operationId = "courseAttendance",
            summary = "Посещаемость курса: прошедшие занятия и сводка по каждому студенту",
            description = "Преподаватель курса, куратор группы или админ; студенту и чужим 403. 404, если курса нет.")
    CourseAttendanceResponse course(@AuthenticationPrincipal Jwt jwt, @PathVariable Long courseId) {
        return CourseAttendanceResponse.from(service.courseSheet(userId(jwt), courseId));
    }

    @GetMapping("/attendance/my")
    @Operation(
            operationId = "myAttendance",
            summary = "Моя посещаемость: сводка по курсам и история занятий (только студент)")
    MyAttendanceResponse my(@AuthenticationPrincipal Jwt jwt) {
        return MyAttendanceResponse.from(service.my(userId(jwt)));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
