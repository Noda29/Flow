package app.flow.analytics.application;

import app.flow.analytics.domain.DayLoad;
import java.time.LocalDate;
import java.util.List;

/** «Статистика недели»: deadlines per day, Monday to Sunday, and the week total («Всего на неделю»). */
public record WeekLoadView(LocalDate weekStart, int total, List<DayLoad> days) {}
