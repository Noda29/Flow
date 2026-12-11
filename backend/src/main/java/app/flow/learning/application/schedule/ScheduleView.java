package app.flow.learning.application.schedule;

import app.flow.learning.application.LessonView;
import java.time.Instant;
import java.util.List;

/** Lessons in {@code [from, to)} ordered by start time. */
public record ScheduleView(Instant from, Instant to, List<LessonView> lessons) {}
