package app.flow.calendar.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class CalendarEventTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final Instant START = Instant.parse("2026-12-20T04:00:00Z");

    @Test
    void should_requireGroupExactlyForGroupEvents_when_created() {
        assertThatThrownBy(() -> event(EventScope.GROUP, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> event(EventScope.PERSONAL, 11L)).isInstanceOf(IllegalArgumentException.class);
        assertThat(event(EventScope.GROUP, 11L).getGroupId()).isEqualTo(11L);
    }

    @Test
    void should_allowPointInTime_when_startEqualsEnd() {
        CalendarEvent e = new CalendarEvent(EventScope.PERSONAL, "Дедлайн", null, START, START, 7L, null, NOW);

        assertThat(e.getEndsAt()).isEqualTo(START);
    }

    @Test
    void should_changeNothing_when_editInvalid() {
        CalendarEvent e = event(EventScope.PERSONAL, null);

        assertThatThrownBy(() -> e.edit("Новое", null, START, START.minusSeconds(1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThat(e.getTitle()).isEqualTo("Субботник");
    }

    @Test
    void should_knowItsOwner_when_asked() {
        assertThat(event(EventScope.PERSONAL, null).isOwnedBy(7L)).isTrue();
        assertThat(event(EventScope.PERSONAL, null).isOwnedBy(8L)).isFalse();
    }

    private static CalendarEvent event(EventScope scope, Long group) {
        return new CalendarEvent(scope, "Субботник", null, START, START.plusSeconds(3600), 7L, group, NOW);
    }
}
