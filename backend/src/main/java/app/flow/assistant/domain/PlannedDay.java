package app.flow.assistant.domain;

import java.time.LocalDate;
import java.util.List;

public record PlannedDay(LocalDate day, List<PlanEntry> entries) {

    public PlannedDay {
        entries = List.copyOf(entries);
    }
}
