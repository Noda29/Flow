package app.flow.calendar.api;

import app.flow.calendar.application.CalendarService;
import app.flow.calendar.application.CreateEventCommand;
import app.flow.calendar.application.EventView;
import app.flow.calendar.domain.CalendarItem;
import app.flow.calendar.domain.EventScope;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;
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
@RequestMapping("/api/calendar")
@Tag(name = "Calendar", description = "Календарь: занятия, дедлайны и события")
class CalendarController {

    private final CalendarService service;

    CalendarController(CalendarService service) {
        this.service = service;
    }

    record CalendarItemResponse(
            String itemType,
            Long sourceId,
            String title,
            String subtype,
            Instant startsAt,
            Instant endsAt,

            @Schema(nullable = true, description = "Описание события; null для занятий и дедлайнов")
            String description) {
        static CalendarItemResponse from(CalendarItem i) {
            return new CalendarItemResponse(
                    i.itemType(), i.sourceId(), i.title(), i.subtype(), i.startsAt(), i.endsAt(), i.description());
        }
    }

    record EventRequest(
            @NotNull EventScope scope,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 1000) String description,
            @NotNull OffsetDateTime startsAt,
            @NotNull OffsetDateTime endsAt,
            Long groupId) {}

    record EditEventRequest(
            @NotBlank @Size(max = 200) String title,
            @Size(max = 1000) String description,
            @NotNull OffsetDateTime startsAt,
            @NotNull OffsetDateTime endsAt) {}

    record EventResponse(
            Long id,
            EventScope scope,
            String title,
            String description,
            Instant startsAt,
            Instant endsAt,
            Long ownerId,
            Long groupId) {
        static EventResponse from(EventView v) {
            return new EventResponse(
                    v.id(), v.scope(), v.title(), v.description(), v.startsAt(), v.endsAt(), v.ownerId(), v.groupId());
        }
    }

    @GetMapping
    @Operation(summary = "Занятия, дедлайны и события за период (обе даты включительно, до 62 дней)")
    List<CalendarItemResponse> items(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.items(userId(jwt), from, to).stream()
                .map(CalendarItemResponse::from)
                .toList();
    }

    @GetMapping("/upcoming")
    @Operation(summary = "Ближайшие события, начиная с текущего момента")
    List<CalendarItemResponse> upcoming(
            @AuthenticationPrincipal Jwt jwt, @RequestParam(defaultValue = "5") @Min(1) @Max(20) int limit) {
        return service.upcoming(userId(jwt), limit).stream()
                .map(CalendarItemResponse::from)
                .toList();
    }

    @PostMapping("/events")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            operationId = "createEvent",
            summary = "Создать событие: PERSONAL (любой), GROUP (куратор или преподаватель группы), COLLEGE (админ)")
    EventResponse create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody EventRequest r) {
        return EventResponse.from(service.create(
                userId(jwt),
                new CreateEventCommand(
                        r.scope(),
                        r.title(),
                        r.description(),
                        r.startsAt().toInstant(),
                        r.endsAt().toInstant(),
                        r.groupId())));
    }

    @PutMapping("/events/{eventId}")
    @Operation(operationId = "updateEvent", summary = "Изменить своё событие")
    EventResponse update(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long eventId, @Valid @RequestBody EditEventRequest r) {
        return EventResponse.from(service.update(
                userId(jwt),
                eventId,
                r.title(),
                r.description(),
                r.startsAt().toInstant(),
                r.endsAt().toInstant()));
    }

    @DeleteMapping("/events/{eventId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(operationId = "deleteEvent", summary = "Удалить своё событие")
    void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable Long eventId) {
        service.delete(userId(jwt), eventId);
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
