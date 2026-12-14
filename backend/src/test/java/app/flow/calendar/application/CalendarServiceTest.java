package app.flow.calendar.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.calendar.domain.Audience;
import app.flow.calendar.domain.CalendarEvent;
import app.flow.calendar.domain.CalendarEventRepository;
import app.flow.calendar.domain.CalendarQueries;
import app.flow.calendar.domain.EventScope;
import app.flow.shared.error.ForbiddenException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CalendarServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-11T09:00:00Z");
    private static final ZoneId BISHKEK = ZoneId.of("Asia/Bishkek");
    private static final Audience STUDENT = new Audience(7L, Set.of(11L), Set.of(11L), false, Set.of(), false);
    private static final Audience CURATOR = new Audience(5L, Set.of(11L), Set.of(11L), false, Set.of(11L), false);
    private static final Audience ADMIN = new Audience(1L, Set.of(), Set.of(), false, Set.of(), true);

    private final CalendarEventRepository events = mock(CalendarEventRepository.class);
    private final CalendarQueries queries = mock(CalendarQueries.class);
    private final AudienceResolver audiences = mock(AudienceResolver.class);
    private final CalendarService service =
            new CalendarService(events, queries, audiences, Clock.fixed(NOW, ZoneOffset.UTC), BISHKEK);

    @BeforeEach
    void setUp() {
        when(audiences.of(7L)).thenReturn(STUDENT);
        when(audiences.of(5L)).thenReturn(CURATOR);
        when(audiences.of(1L)).thenReturn(ADMIN);
        when(events.save(any(CalendarEvent.class))).thenAnswer(inv -> inv.getArgument(0));
    }

    @Test
    void should_letEveryoneCreatePersonalEvents_when_scopePersonal() {
        assertThat(service.create(7L, command(EventScope.PERSONAL, null)).ownerId())
                .isEqualTo(7L);
    }

    @Test
    void should_letOnlyGroupStaffPublishGroupEvents_when_scopeGroup() {
        assertThat(service.create(5L, command(EventScope.GROUP, 11L)).groupId()).isEqualTo(11L);
        assertThatThrownBy(() -> service.create(7L, command(EventScope.GROUP, 11L)))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.create(5L, command(EventScope.GROUP, 12L)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void should_rejectAsBadRequest_when_groupEventHasNoGroup() {
        // Every role, including those whose managed-group set is empty (immutable sets reject contains(null)).
        for (Long user : new Long[] {7L, 5L, 1L}) {
            assertThatThrownBy(() -> service.create(user, command(EventScope.GROUP, null)))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("groupId");
        }
        verify(events, never()).save(any());
    }

    @Test
    void should_letOnlyAdminPublishCollegeEvents_when_scopeCollege() {
        assertThat(service.create(1L, command(EventScope.COLLEGE, null)).scope())
                .isEqualTo(EventScope.COLLEGE);
        assertThatThrownBy(() -> service.create(5L, command(EventScope.COLLEGE, null)))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void should_askForLocalDayBounds_when_listingPeriod() {
        service.items(7L, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));

        // 1 Dec 00:00 and 1 Jan 00:00 in Bishkek (UTC+6).
        verify(queries)
                .itemsBetween(STUDENT, Instant.parse("2026-11-30T18:00:00Z"), Instant.parse("2026-12-31T18:00:00Z"));
    }

    @Test
    void should_rejectPeriod_when_reversedOrTooLong() {
        assertThatThrownBy(() -> service.items(7L, LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.items(7L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 6, 1)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void should_refuseEditing_when_notOwner() {
        CalendarEvent foreign =
                new CalendarEvent(EventScope.PERSONAL, "Чужое", null, NOW, NOW.plusSeconds(60), 8L, null, NOW);
        when(events.findById(3L)).thenReturn(Optional.of(foreign));

        assertThatThrownBy(() -> service.update(7L, 3L, "x", null, NOW, NOW)).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.delete(7L, 3L)).isInstanceOf(ForbiddenException.class);
        verify(events, never()).delete(any());
    }

    private static CreateEventCommand command(EventScope scope, Long group) {
        return new CreateEventCommand(scope, "Встреча", null, NOW.plusSeconds(3600), NOW.plusSeconds(7200), group);
    }
}
