package app.flow.assistant.application.action;

import app.flow.assistant.application.AssistantAction;
import app.flow.assistant.application.AssistantReply;
import app.flow.assistant.application.AssistantRequest;
import app.flow.assistant.application.RiskService;
import java.util.List;
import org.springframework.stereotype.Component;

/** Re-estimates risk now (estimates otherwise refresh after task changes, while time keeps running). */
@Component
class RecalculateRisksAction implements AssistantAction {

    private final RiskService risks;

    RecalculateRisksAction(RiskService risks) {
        this.risks = risks;
    }

    @Override
    public String id() {
        return "recalculate-risks";
    }

    @Override
    public String title() {
        return "Обновить оценку рисков";
    }

    @Override
    public String description() {
        return "Пересчитывает риск по всем открытым задачам с учётом текущего времени";
    }

    @Override
    public AssistantReply execute(AssistantRequest request) {
        int scored = risks.recalculateForStudent(request.userId());
        return new AssistantReply(id(), "Оценка обновлена, задач: " + scored, List.of());
    }
}
