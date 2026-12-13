package app.flow.notification.api;

import app.flow.notification.application.NotificationService;
import app.flow.notification.application.NotificationView;
import app.flow.notification.domain.NotificationType;
import app.flow.shared.api.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.time.Instant;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The bell of the current user. The client polls {@code unread-count}; there is no WebSocket. */
@RestController
@RequestMapping("/api/notifications")
@Tag(name = "Notifications", description = "Уведомления текущего пользователя")
class NotificationController {

    private final NotificationService service;

    NotificationController(NotificationService service) {
        this.service = service;
    }

    record NotificationResponse(
            Long id, NotificationType type, String title, String body, Long taskId, Instant createdAt, boolean read) {
        static NotificationResponse from(NotificationView v) {
            return new NotificationResponse(v.id(), v.type(), v.title(), v.body(), v.taskId(), v.createdAt(), v.read());
        }
    }

    record UnreadCountResponse(long unread) {}

    record MarkedResponse(int marked) {}

    @GetMapping
    @Operation(operationId = "notifications", summary = "Уведомления, новые сверху")
    PageResponse<NotificationResponse> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "false") boolean unreadOnly,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.from(service.list(userId(jwt), unreadOnly, page, size), NotificationResponse::from);
    }

    @GetMapping("/unread-count")
    @Operation(summary = "Число непрочитанных (для значка колокольчика)")
    UnreadCountResponse unreadCount(@AuthenticationPrincipal Jwt jwt) {
        return new UnreadCountResponse(service.unreadCount(userId(jwt)));
    }

    @PostMapping("/{notificationId}/read")
    @Operation(summary = "Отметить прочитанным")
    NotificationResponse markRead(@AuthenticationPrincipal Jwt jwt, @PathVariable Long notificationId) {
        return NotificationResponse.from(service.markRead(userId(jwt), notificationId));
    }

    @PostMapping("/read-all")
    @Operation(summary = "Отметить все прочитанными")
    MarkedResponse markAllRead(@AuthenticationPrincipal Jwt jwt) {
        return new MarkedResponse(service.markAllRead(userId(jwt)));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
