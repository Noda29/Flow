package app.flow.community.api;

import app.flow.community.application.ChatView;
import app.flow.community.application.CommunityService;
import app.flow.community.application.MessageView;
import app.flow.community.domain.ChatKind;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Chats; the client polls {@code messages?after=<last id>} every 4 seconds (no WebSocket). */
@RestController
@RequestMapping("/api/community/chats")
@Tag(name = "Community", description = "Чаты групп и личные сообщения")
class CommunityController {

    private final CommunityService service;

    CommunityController(CommunityService service) {
        this.service = service;
    }

    record ChatResponse(Long id, ChatKind kind, String title, String lastMessage, Instant lastMessageAt, int unread) {
        static ChatResponse from(ChatView v) {
            return new ChatResponse(v.id(), v.kind(), v.title(), v.lastMessage(), v.lastMessageAt(), v.unread());
        }
    }

    record MessageResponse(Long id, Long chatId, Long authorId, String authorName, String body, Instant createdAt) {
        static MessageResponse from(MessageView v) {
            return new MessageResponse(v.id(), v.chatId(), v.authorId(), v.authorName(), v.body(), v.createdAt());
        }
    }

    record OpenDirectRequest(@NotNull Long userId) {}

    record OpenDirectResponse(Long chatId) {}

    record SendRequest(@NotBlank @Size(max = 2000) String body) {}

    @GetMapping
    @Operation(summary = "Мои чаты: чаты групп и личные, сначала с недавними сообщениями; unread: чужие непрочитанные")
    List<ChatResponse> chats(@AuthenticationPrincipal Jwt jwt) {
        return service.chats(userId(jwt)).stream().map(ChatResponse::from).toList();
    }

    @PostMapping("/direct")
    @Operation(summary = "Открыть личный чат с пользователем (создаётся при первом обращении)")
    OpenDirectResponse openDirect(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OpenDirectRequest request) {
        return new OpenDirectResponse(service.openDirect(userId(jwt), request.userId()));
    }

    @GetMapping("/{chatId}/messages")
    @Operation(
            summary = "Сообщения: без after последние, с after только новее (опрос раз в 4 с). "
                    + "Помечает чат прочитанным до самого нового из возвращённых сообщений (сбрасывает unread)")
    List<MessageResponse> messages(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable Long chatId,
            @RequestParam(required = false) Long after,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int limit) {
        return service.messages(userId(jwt), chatId, after, limit).stream()
                .map(MessageResponse::from)
                .toList();
    }

    @PostMapping("/{chatId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    MessageResponse send(
            @AuthenticationPrincipal Jwt jwt, @PathVariable Long chatId, @Valid @RequestBody SendRequest request) {
        return MessageResponse.from(service.send(userId(jwt), chatId, request.body()));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
