package app.flow.calendar.domain;

import java.util.Optional;

/** Domain port; Spring Data in {@code calendar.infra}. */
public interface CalendarEventRepository {

    <E extends CalendarEvent> E save(E event);

    Optional<CalendarEvent> findById(Long id);

    void delete(CalendarEvent event);
}
