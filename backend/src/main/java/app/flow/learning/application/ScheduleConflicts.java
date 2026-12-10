package app.flow.learning.application;

import app.flow.shared.error.ConflictException;
import java.util.Map;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Turns a broken EXCLUDE constraint into a message a person understands. The database is the source of truth for
 * double bookings (it is race-free); the application only explains what happened.
 */
final class ScheduleConflicts {

    private static final Map<String, String> MESSAGES = Map.of(
            "ex_lessons_room_overlap", "Аудитория уже занята в это время",
            "ex_lessons_group_overlap", "У группы уже есть занятие в это время",
            "ex_lessons_teacher_overlap", "Преподаватель уже ведёт занятие в это время");

    private ScheduleConflicts() {}

    /** Returns a {@link ConflictException} for a known overlap, otherwise rethrows the original exception. */
    static ConflictException translate(DataIntegrityViolationException ex) {
        String cause = String.valueOf(ex.getMostSpecificCause().getMessage());
        return MESSAGES.entrySet().stream()
                .filter(entry -> cause.contains(entry.getKey()))
                .findFirst()
                .map(entry -> new ConflictException(entry.getValue()))
                .orElseThrow(() -> ex);
    }
}
