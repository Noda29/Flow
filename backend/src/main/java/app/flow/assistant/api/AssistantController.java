package app.flow.assistant.api;

import app.flow.assistant.application.AssistantAction;
import app.flow.assistant.application.AssistantReply;
import app.flow.assistant.application.AssistantRequest;
import app.flow.assistant.application.AssistantService;
import app.flow.assistant.application.ExplainedPlan;
import app.flow.assistant.application.ExplainedRisk;
import app.flow.assistant.application.ReplyItem;
import app.flow.assistant.domain.PlanEntry;
import app.flow.assistant.domain.PlannedDay;
import app.flow.assistant.domain.PlanningMode;
import app.flow.assistant.domain.RiskLevel;
import app.flow.assistant.domain.ScorerKind;
import app.flow.assistant.domain.StoredRisk;
import app.flow.assistant.domain.StudyPlan;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** «Помощник Флоу»: a menu of commands plus typed endpoints for the risk list and the study plan. */
@RestController
@RequestMapping("/api/assistant")
@Tag(name = "Assistant", description = "Помощник Флоу: риски дедлайнов, план, команды")
class AssistantController {

    private final AssistantService service;

    AssistantController(AssistantService service) {
        this.service = service;
    }

    record ActionResponse(String id, String title, String description) {
        static ActionResponse from(AssistantAction a) {
            return new ActionResponse(a.id(), a.title(), a.description());
        }
    }

    /**
     * Parameters are optional text values, e.g. {@code {"mode": "EARLIEST_DEADLINE", "days": "5"}}. Names and values
     * must not be null or too long; {@link AssistantRequest} checks the same rules again.
     */
    record ExecuteRequest(
            @Size(max = AssistantRequest.MAX_PARAMS)
            Map<
                            @NotBlank @Size(max = AssistantRequest.MAX_KEY_LENGTH) String,
                            @NotNull @Size(max = AssistantRequest.MAX_VALUE_LENGTH) String>
                    params) {}

    record ReplyItemResponse(String title, String detail, String tag) {
        static ReplyItemResponse from(ReplyItem i) {
            return new ReplyItemResponse(i.title(), i.detail(), i.tag());
        }
    }

    record ReplyResponse(String actionId, String message, List<ReplyItemResponse> items) {
        static ReplyResponse from(AssistantReply r) {
            return new ReplyResponse(
                    r.actionId(),
                    r.message(),
                    r.items().stream().map(ReplyItemResponse::from).toList());
        }
    }

    record RiskResponse(
            Long assignmentId,
            Long taskId,
            String title,
            Instant deadline,
            double probability,
            RiskLevel level,
            ScorerKind scorer,
            Instant scoredAt,
            List<String> reasons) {
        static RiskResponse from(ExplainedRisk e) {
            StoredRisk r = e.risk();
            return new RiskResponse(
                    r.assignmentId(),
                    r.taskId(),
                    r.title(),
                    r.deadline(),
                    r.score().probability(),
                    r.score().level(),
                    r.score().scorer(),
                    r.scoredAt(),
                    e.reasons());
        }
    }

    record PlanEntryResponse(
            Long assignmentId,
            Long taskId,
            String title,
            Instant deadline,
            RiskLevel risk,
            boolean fitsBeforeDeadline,
            List<String> reasons) {
        static PlanEntryResponse from(PlanEntry e, ExplainedPlan explained) {
            return new PlanEntryResponse(
                    e.assignmentId(),
                    e.taskId(),
                    e.title(),
                    e.deadline(),
                    e.risk(),
                    e.fitsBeforeDeadline(),
                    explained.reasonsOf(e.assignmentId()));
        }
    }

    record PlannedDayResponse(LocalDate day, List<PlanEntryResponse> entries) {
        static PlannedDayResponse from(PlannedDay d, ExplainedPlan explained) {
            return new PlannedDayResponse(
                    d.day(),
                    d.entries().stream()
                            .map(e -> PlanEntryResponse.from(e, explained))
                            .toList());
        }
    }

    record PlanResponse(PlanningMode mode, List<PlannedDayResponse> days, List<PlanEntryResponse> unplanned) {
        static PlanResponse from(ExplainedPlan explained) {
            StudyPlan p = explained.plan();
            return new PlanResponse(
                    p.mode(),
                    p.days().stream()
                            .map(d -> PlannedDayResponse.from(d, explained))
                            .toList(),
                    p.unplanned().stream()
                            .map(e -> PlanEntryResponse.from(e, explained))
                            .toList());
        }
    }

    @GetMapping("/actions")
    @Operation(summary = "Что умеет помощник (кнопки чата)")
    List<ActionResponse> actions() {
        return service.actions().stream().map(ActionResponse::from).toList();
    }

    @PostMapping("/actions/{actionId}")
    @Operation(summary = "Выполнить команду помощника (студент)")
    ReplyResponse execute(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable String actionId,
            @Valid @RequestBody(required = false) ExecuteRequest request) {
        Map<String, String> params = request == null ? Map.of() : request.params();
        return ReplyResponse.from(service.execute(userId(jwt), actionId, params));
    }

    @GetMapping("/risks")
    @Operation(summary = "Риск сорвать дедлайн по открытым задачам с причинами (до 3), сначала самые рискованные")
    List<RiskResponse> risks(@AuthenticationPrincipal Jwt jwt) {
        return service.explainedRisks(userId(jwt)).stream()
                .map(RiskResponse::from)
                .toList();
    }

    @GetMapping("/plan")
    @Operation(summary = "План по дням: HIGHEST_RISK (сначала рискованные) или EARLIEST_DEADLINE")
    PlanResponse plan(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "HIGHEST_RISK") PlanningMode mode,
            @RequestParam(defaultValue = "7") @Min(1) @Max(31) int days,
            @RequestParam(defaultValue = "2") @Min(1) @Max(10) int perDay) {
        return PlanResponse.from(service.explainedPlan(userId(jwt), mode, days, perDay));
    }

    private static Long userId(Jwt jwt) {
        return Long.valueOf(jwt.getSubject());
    }
}
