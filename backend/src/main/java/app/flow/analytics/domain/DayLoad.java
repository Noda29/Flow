package app.flow.analytics.domain;

import java.time.LocalDate;

/** Number of the student's deadlines on one local day («Нагрузка по дням»). */
public record DayLoad(LocalDate day, int due) {}
