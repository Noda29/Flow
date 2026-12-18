package app.flow.assistant.api;

import app.flow.assistant.application.RiskRadarService;
import app.flow.assistant.domain.RiskRadar;
import app.flow.assistant.domain.StudentRiskStatus;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** «Радар рисков» of the assistant for curators and administrators. */
@RestController
@RequestMapping("/api/assistant/curator")
@Tag(name = "Assistant", description = "Помощник Флоу: риски дедлайнов, план, команды")
class RiskRadarController {

    private final RiskRadarService service;

    RiskRadarController(RiskRadarService service) {
        this.service = service;
    }

    record RadarStudentResponse(
            Long studentId,
            String fullName,
            String email,
            String groupCode,
            int highRiskTasksCount,
            double maxRiskProbability,
            Integer attendancePercent,
            BigDecimal tuitionDebt,
            String currency,
            StudentRiskStatus riskStatus,
            List<String> factors) {

        static RadarStudentResponse from(RiskRadar.Entry e) {
            return new RadarStudentResponse(
                    e.studentId(),
                    e.fullName(),
                    e.email(),
                    e.groupCode(),
                    e.signals().highRiskTasksCount(),
                    e.signals().maxRiskProbability(),
                    e.signals().attendancePercent(),
                    e.signals().tuitionDebt(),
                    e.signals().currency(),
                    e.status(),
                    e.factors());
        }
    }

    record RadarSummaryResponse(int totalStudents, int criticalCount, int attentionCount, int okCount) {
        static RadarSummaryResponse from(RiskRadar.Summary s) {
            return new RadarSummaryResponse(s.totalStudents(), s.criticalCount(), s.attentionCount(), s.okCount());
        }
    }

    record RiskRadarResponse(RadarSummaryResponse summary, List<RadarStudentResponse> students) {
        static RiskRadarResponse from(RiskRadar r) {
            return new RiskRadarResponse(
                    RadarSummaryResponse.from(r.summary()),
                    r.students().stream().map(RadarStudentResponse::from).toList());
        }
    }

    @GetMapping("/risk-radar")
    @Operation(
            operationId = "getRiskRadar",
            summary = "Радар рисков: студенты своих групп (куратор) или выбранной/всех групп (админ), "
                    + "сначала CRITICAL, затем ATTENTION и OK")
    RiskRadarResponse riskRadar(@AuthenticationPrincipal Jwt jwt, @RequestParam(required = false) Long groupId) {
        return RiskRadarResponse.from(service.radar(Long.valueOf(jwt.getSubject()), groupId));
    }
}
