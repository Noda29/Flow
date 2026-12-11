package app.flow.assistant.application.action;

import app.flow.assistant.application.AssistantAction;
import app.flow.assistant.application.AssistantReply;
import app.flow.assistant.application.AssistantRequest;
import app.flow.assistant.application.PlanningService;
import app.flow.assistant.application.ReplyItem;
import app.flow.assistant.domain.PlanEntry;
import app.flow.assistant.domain.PlanningMode;
import app.flow.assistant.domain.StudyPlan;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Component;

/** «Составить план»: spreads open tasks over the next days. Params: mode, days (7), perDay (2). */
@Component
class MakePlanAction implements AssistantAction {

    static final int DEFAULT_DAYS = 7;
    static final int DEFAULT_PER_DAY = 2;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("dd.MM, EEE", Locale.of("ru"));

    private final PlanningService planning;

    MakePlanAction(PlanningService planning) {
        this.planning = planning;
    }

    @Override
    public String id() {
        return "make-plan";
    }

    @Override
    public String title() {
        return "Составить план";
    }

    @Override
    public String description() {
        return "Раскладывает задачи по дням: сначала самые рискованные или самые срочные";
    }

    @Override
    public AssistantReply execute(AssistantRequest request) {
        StudyPlan plan = planning.plan(
                request.userId(),
                request.enumParam("mode", PlanningMode.class, PlanningMode.HIGHEST_RISK),
                request.intParam("days", DEFAULT_DAYS),
                request.intParam("perDay", DEFAULT_PER_DAY));
        List<ReplyItem> items = new ArrayList<>();
        plan.days()
                .forEach(day -> day.entries()
                        .forEach(e -> items.add(new ReplyItem(
                                e.title(),
                                detail(DAY.format(day.day()), e),
                                e.risk().name()))));
        plan.unplanned()
                .forEach(e -> items.add(new ReplyItem(
                        e.title(), "не поместилось в план", e.risk().name())));
        int planned = items.size() - plan.unplanned().size();
        String message = items.isEmpty()
                ? "Открытых задач с дедлайном нет, план пуст"
                : "План на " + plan.days().size() + " дн.: задач " + planned
                        + (plan.unplanned().isEmpty()
                                ? ""
                                : ", не поместилось " + plan.unplanned().size());
        return new AssistantReply(id(), message, items);
    }

    private static String detail(String day, PlanEntry entry) {
        return entry.fitsBeforeDeadline() ? day : day + " · впритык к сроку или позже";
    }
}
