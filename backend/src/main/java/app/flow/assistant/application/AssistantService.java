package app.flow.assistant.application;

import app.flow.assistant.domain.PlanningMode;
import app.flow.assistant.domain.StoredRisk;
import app.flow.assistant.domain.StudyPlan;
import app.flow.identity.application.UserQueryService;
import app.flow.identity.domain.Role;
import app.flow.shared.error.ForbiddenException;
import app.flow.shared.error.NotFoundException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;

/** Entry point of «Помощник Флоу» for students: the command menu, running a command, and typed risk/plan views. */
@Service
public class AssistantService {

    private final Map<String, AssistantAction> actions = new LinkedHashMap<>();
    private final RiskService risks;
    private final PlanningService planning;
    private final UserQueryService users;

    public AssistantService(
            List<AssistantAction> actions, RiskService risks, PlanningService planning, UserQueryService users) {
        actions.forEach(a -> {
            if (this.actions.put(a.id(), a) != null) {
                throw new IllegalStateException("Two assistant actions with id " + a.id());
            }
        });
        this.risks = risks;
        this.planning = planning;
        this.users = users;
    }

    public List<AssistantAction> actions() {
        return List.copyOf(actions.values());
    }

    public AssistantReply execute(Long userId, String actionId, Map<String, String> params) {
        requireStudent(userId);
        AssistantAction action = actions.get(actionId);
        if (action == null) {
            throw new NotFoundException("Помощник не умеет «" + actionId + "»");
        }
        return action.execute(new AssistantRequest(userId, params));
    }

    public List<StoredRisk> risks(Long userId) {
        requireStudent(userId);
        return risks.risksOf(userId);
    }

    public StudyPlan plan(Long userId, PlanningMode mode, int days, int perDay) {
        requireStudent(userId);
        return planning.plan(userId, mode, days, perDay);
    }

    private void requireStudent(Long userId) {
        if (users.getById(userId).role() != Role.STUDENT) {
            throw new ForbiddenException("Помощник Флоу работает с задачами студента");
        }
    }
}
