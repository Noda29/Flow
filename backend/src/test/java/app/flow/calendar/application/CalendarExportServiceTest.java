package app.flow.calendar.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import app.flow.calendar.domain.Audience;
import app.flow.calendar.domain.CalendarItem;
import app.flow.calendar.domain.CalendarQueries;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class CalendarExportServiceTest {

    private static final ZoneId BISHKEK = ZoneId.of("Asia/Bishkek"); // UTC+6
    // 19 December 2026, 12:30 in Bishkek.
    private static final Instant NOW = Instant.parse("2026-12-19T06:30:00Z");

    private final CalendarQueries queries = mock(CalendarQueries.class);
    private final AudienceResolver audiences = mock(AudienceResolver.class);
    private final Audience audience = new Audience(5L, Set.of(11L), Set.of(11L), false, Set.of(), false);
    private final CalendarExportService service =
            new CalendarExportService(queries, audiences, Clock.fixed(NOW, BISHKEK), BISHKEK);

    @BeforeEach
    void setUp() {
        when(audiences.of(5L)).thenReturn(audience);
    }

    @Test
    void should_exportFromWeekAgoToTwoMonthsAhead_when_noRangeGiven() {
        when(queries.itemsBetween(any(), any(), any())).thenReturn(List.of());

        service.exportIcs(5L, null, null);

        // 12 Dec 00:00 Bishkek .. 18 Feb 00:00 Bishkek (17 Feb included), as UTC instants.
        verify(queries)
                .itemsBetween(audience, Instant.parse("2026-12-11T18:00:00Z"), Instant.parse("2027-02-17T18:00:00Z"));
    }

    @Test
    void should_useGivenDaysInCollegeZone_when_rangeGiven() {
        when(queries.itemsBetween(any(), any(), any())).thenReturn(List.of());

        service.exportIcs(5L, LocalDate.of(2026, 12, 21), LocalDate.of(2026, 12, 21));

        verify(queries)
                .itemsBetween(audience, Instant.parse("2026-12-20T18:00:00Z"), Instant.parse("2026-12-21T18:00:00Z"));
    }

    @Test
    void should_renderItemsWithGenerationTimeAsStamp_when_exported() {
        CalendarItem lesson = new CalendarItem(
                "LESSON",
                1L,
                "ООП",
                "PRACTICE",
                Instant.parse("2026-12-21T04:40:00Z"),
                Instant.parse("2026-12-21T06:10:00Z"),
                null,
                "101",
                null);
        when(queries.itemsBetween(any(), any(), any())).thenReturn(List.of(lesson));

        String ics = service.exportIcs(5L, null, null);

        assertThat(ics).contains("SUMMARY:ООП (Практика)").contains("DTSTAMP:20261219T063000Z");
    }

    @Test
    void should_reject_when_rangeReversedOrTooLong() {
        assertThatThrownBy(() -> service.exportIcs(5L, LocalDate.of(2026, 12, 20), LocalDate.of(2026, 12, 19)))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.exportIcs(5L, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 4, 4)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(queries, never()).itemsBetween(any(), any(), any());
    }

    @Test
    void should_accept_when_rangeIsExactlyTheMaximum() {
        when(queries.itemsBetween(any(), any(), any())).thenReturn(List.of());
        LocalDate from = LocalDate.of(2026, 1, 1);

        assertThat(service.exportIcs(5L, from, from.plusDays(CalendarExportService.MAX_RANGE_DAYS)))
                .contains("BEGIN:VCALENDAR");
    }
}
