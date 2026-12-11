package app.flow.calendar.infra;

import app.flow.calendar.domain.CalendarEvent;
import app.flow.calendar.domain.CalendarEventRepository;
import org.springframework.data.jpa.repository.JpaRepository;

interface JpaCalendarEventRepository extends JpaRepository<CalendarEvent, Long>, CalendarEventRepository {}
