package app.flow.calendar.application;

import static org.assertj.core.api.Assertions.assertThat;

import app.flow.calendar.domain.CalendarItem;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class IcsCalendarTest {

    private static final Instant STAMP = Instant.parse("2026-12-19T06:30:00Z");
    private static final Instant START = Instant.parse("2026-12-21T03:00:00Z");
    private static final Instant END = Instant.parse("2026-12-21T04:30:00Z");

    private static CalendarItem lesson(String topic, String room) {
        return new CalendarItem("LESSON", 12L, "Базы данных", "LECTURE", START, END, null, room, topic);
    }

    private static CalendarItem deadline() {
        return new CalendarItem("TASK_DEADLINE", 7L, "ER-диаграмма", "TEACHER", END, END, null, null, null);
    }

    private static CalendarItem event(String description) {
        return new CalendarItem("EVENT", 3L, "Встреча с куратором", "GROUP", START, END, description, null, null);
    }

    @Test
    void should_wrapEventsInOneCalendarWithRequiredProperties_when_rendered() {
        String ics = IcsCalendar.render(List.of(lesson(null, "101"), deadline()), STAMP);

        assertThat(ics).startsWith("BEGIN:VCALENDAR\r\nVERSION:2.0\r\nPRODID:").endsWith("END:VCALENDAR\r\n");
        assertThat(count(ics, "BEGIN:VEVENT\r\n")).isEqualTo(2);
        assertThat(count(ics, "END:VEVENT\r\n")).isEqualTo(2);
        assertThat(count(ics, "DTSTAMP:20261219T063000Z\r\n")).isEqualTo(2);
    }

    @Test
    void should_endEveryLineWithCrlf_when_rendered() {
        String ics = IcsCalendar.render(List.of(lesson("Ключи", "101"), event("a\nb")), STAMP);

        // No bare LF or CR: every line break is CRLF.
        assertThat(ics.replace("\r\n", "")).doesNotContain("\n").doesNotContain("\r");
    }

    @Test
    void should_describeLessonWithRoomTypeAndTopic_when_lessonRendered() {
        String ics = IcsCalendar.render(List.of(lesson("Нормализация", "LAB-3")), STAMP);

        assertThat(ics)
                .contains("UID:lesson-12@flow\r\n")
                .contains("DTSTART:20261221T030000Z\r\n")
                .contains("DTEND:20261221T043000Z\r\n")
                .contains("SUMMARY:Базы данных (Лекция)\r\n")
                .contains("LOCATION:Ауд. LAB-3\r\n")
                .contains("DESCRIPTION:Лекция\\nТема: Нормализация\r\n");
    }

    @Test
    void should_omitLocation_when_itemHasNoRoom() {
        String ics = IcsCalendar.render(List.of(deadline(), event(null)), STAMP);

        assertThat(ics).doesNotContain("LOCATION");
    }

    @Test
    void should_renderDeadlineAsMoment_when_taskDeadlineRendered() {
        String ics = IcsCalendar.render(List.of(deadline()), STAMP);

        assertThat(ics)
                .contains("UID:task-deadline-7@flow\r\n")
                .contains("DTSTART:20261221T043000Z\r\nDTEND:20261221T043000Z\r\n")
                .contains("SUMMARY:Дедлайн: ER-диаграмма\r\n")
                .contains("DESCRIPTION:Задача от преподавателя\r\n");
    }

    @Test
    void should_useScopeLabel_when_eventHasNoDescription() {
        assertThat(IcsCalendar.render(List.of(event(null)), STAMP)).contains("DESCRIPTION:Событие группы\r\n");
    }

    @Test
    void should_escapeSpecialCharacters_when_textHasThem() {
        String ics = IcsCalendar.render(List.of(event("Кабинет 3; взять: ноутбук, зарядку\nи C:\\docs")), STAMP);

        // The Cyrillic line is longer than 75 octets and gets folded: compare the unfolded text.
        assertThat(ics.replace("\r\n ", ""))
                .contains("DESCRIPTION:Кабинет 3\\; взять: ноутбук\\, зарядку\\nи C:\\\\docs\r\n");
    }

    @Test
    void should_escapeEveryKindOfLineBreak_when_escaping() {
        assertThat(IcsCalendar.escape("a\r\nb\nc\rd")).isEqualTo("a\\nb\\nc\\nd");
        // Backslash is escaped first, so an escaped separator is not escaped twice.
        assertThat(IcsCalendar.escape("\\,")).isEqualTo("\\\\\\,");
    }

    @Test
    void should_foldLongLinesAt75OctetsWithoutSplittingCharacters_when_textIsLong() {
        String longDescription = "Очень длинное описание события, ".repeat(10);
        String ics = IcsCalendar.render(List.of(event(longDescription)), STAMP);

        String[] lines = ics.split("\r\n");
        assertThat(lines)
                .allSatisfy(line -> assertThat(line.getBytes(StandardCharsets.UTF_8).length)
                        .isLessThanOrEqualTo(IcsCalendar.MAX_LINE_OCTETS));
        // Continuation lines start with one space; unfolding (RFC 5545 3.1) restores the original value.
        assertThat(Arrays.stream(lines).filter(l -> l.startsWith(" ")).count()).isGreaterThan(3);
        String unfolded = ics.replace("\r\n ", "");
        assertThat(unfolded).contains("DESCRIPTION:" + IcsCalendar.escape(longDescription) + "\r\n");
    }

    @Test
    void should_countMultiByteCharactersAsOctets_when_folding() {
        StringBuilder out = new StringBuilder();
        // 40 Cyrillic letters = 80 octets: must be split although it is only 40 chars.
        IcsCalendar.line(out, "Я".repeat(40));

        String[] parts = out.toString().split("\r\n");
        assertThat(parts).hasSize(2);
        assertThat(parts[0]).isEqualTo("Я".repeat(37)); // 74 octets, the 38th letter would make 76
        assertThat(parts[1]).isEqualTo(" " + "Я".repeat(3));
    }

    @Test
    void should_renderValidEmptyCalendar_when_noItems() {
        String ics = IcsCalendar.render(List.of(), STAMP);

        assertThat(ics).contains("BEGIN:VCALENDAR").contains("END:VCALENDAR").doesNotContain("VEVENT");
    }

    private static int count(String text, String part) {
        return text.split(java.util.regex.Pattern.quote(part), -1).length - 1;
    }
}
