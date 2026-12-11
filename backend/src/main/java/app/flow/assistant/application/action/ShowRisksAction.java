package app.flow.assistant.application.action;

import app.flow.assistant.application.AssistantAction;
import app.flow.assistant.application.AssistantReply;
import app.flow.assistant.application.AssistantRequest;
import app.flow.assistant.application.ReplyItem;
import app.flow.assistant.application.RiskService;
import app.flow.assistant.domain.RiskLevel;
import app.flow.assistant.domain.StoredRisk;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.springframework.stereotype.Component;

/** «Где я рискую не успеть?»: open tasks by risk, highest first. */
@Component
class ShowRisksAction implements AssistantAction {

    private final RiskService risks;
    private final DateTimeFormatter format;

    ShowRisksAction(RiskService risks, ZoneId zone) {
        this.risks = risks;
        this.format = DateTimeFormatter.ofPattern("dd.MM HH:mm").withZone(zone);
    }

    @Override
    public String id() {
        return "show-risks";
    }

    @Override
    public String title() {
        return "Где я рискую не успеть";
    }

    @Override
    public String description() {
        return "Открытые задачи, отсортированные по риску сорвать дедлайн";
    }

    @Override
    public AssistantReply execute(AssistantRequest request) {
        List<StoredRisk> found = risks.risksOf(request.userId());
        long high =
                found.stream().filter(r -> r.score().level() == RiskLevel.HIGH).count();
        String message = found.isEmpty()
                ? "Открытых задач с дедлайном нет, рисковать нечем"
                : "Задач с высоким риском: " + high + " из " + found.size();
        List<ReplyItem> items = found.stream()
                .map(r -> new ReplyItem(
                        r.title(),
                        "Срок: " + format.format(r.deadline()),
                        r.score().level().name()))
                .toList();
        return new AssistantReply(id(), message, items);
    }
}
