package app.flow.calendar.application;

import app.flow.calendar.domain.CalendarItem;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * Renders calendar items as an RFC 5545 iCalendar file (.ics), without a library.
 *
 * <p>What the RFC requires and this class does: lines end with CRLF (3.1); lines longer than 75 octets of UTF-8 are
 * folded with CRLF + space, never inside a multi-byte character (3.1); TEXT values escape backslash, semicolon, comma
 * and line breaks (3.3.11); times are UTC with the {@code Z} suffix (3.3.5), so no VTIMEZONE is needed; every VEVENT
 * has UID and DTSTAMP (3.6.1).
 *
 * <p>The UID is stable ({@code lesson-12@flow}): importing a newer export updates the same events instead of
 * duplicating them.
 */
public final class IcsCalendar {

    static final String CRLF = "\r\n";
    static final int MAX_LINE_OCTETS = 75;

    private static final DateTimeFormatter UTC_TIME =
            DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'", Locale.ROOT).withZone(ZoneOffset.UTC);

    /** Russian labels of subtypes, keyed by "itemType:subtype" (the same subtype means different things). */
    private static final Map<String, String> LABELS = Map.ofEntries(
            Map.entry("LESSON:LECTURE", "Лекция"),
            Map.entry("LESSON:PRACTICE", "Практика"),
            Map.entry("LESSON:LAB_WORK", "Лабораторная работа"),
            Map.entry("LESSON:EXAM", "Экзамен"),
            Map.entry("TASK_DEADLINE:PERSONAL", "Личная задача"),
            Map.entry("TASK_DEADLINE:TEACHER", "Задача от преподавателя"),
            Map.entry("TASK_DEADLINE:GROUP", "Групповая задача"),
            Map.entry("EVENT:PERSONAL", "Личное событие"),
            Map.entry("EVENT:GROUP", "Событие группы"),
            Map.entry("EVENT:COLLEGE", "Событие колледжа"));

    /** What a VEVENT says about each kind of item; a new kind of item is a new entry, not an if/else. */
    private static final Map<String, Function<CalendarItem, Text>> TEXTS = Map.of(
            "LESSON",
                    item -> new Text(
                            item.title() + " (" + label(item) + ")",
                            item.topic() == null ? label(item) : label(item) + "\nТема: " + item.topic(),
                            item.location() == null ? null : "Ауд. " + item.location()),
            "TASK_DEADLINE", item -> new Text("Дедлайн: " + item.title(), label(item), null),
            "EVENT",
                    item -> new Text(
                            item.title(), item.description() == null ? label(item) : item.description(), null));

    private IcsCalendar() {}

    /**
     * @param stamp DTSTAMP of every event: the moment the file was generated
     */
    public static String render(List<CalendarItem> items, Instant stamp) {
        StringBuilder out = new StringBuilder();
        line(out, "BEGIN:VCALENDAR");
        line(out, "VERSION:2.0");
        line(out, "PRODID:-//FLOW//Calendar export//RU");
        line(out, "CALSCALE:GREGORIAN");
        line(out, "METHOD:PUBLISH");
        line(out, "X-WR-CALNAME:FLOW");
        for (CalendarItem item : items) {
            event(out, item, stamp);
        }
        line(out, "END:VCALENDAR");
        return out.toString();
    }

    private static void event(StringBuilder out, CalendarItem item, Instant stamp) {
        Text text = TEXTS.getOrDefault(item.itemType(), IcsCalendar::fallback).apply(item);
        line(out, "BEGIN:VEVENT");
        line(
                out,
                "UID:" + item.itemType().toLowerCase(Locale.ROOT).replace('_', '-') + "-" + item.sourceId() + "@flow");
        line(out, "DTSTAMP:" + UTC_TIME.format(stamp));
        line(out, "DTSTART:" + UTC_TIME.format(item.startsAt()));
        // A deadline is a moment: DTEND = DTSTART is a valid zero-length event.
        line(out, "DTEND:" + UTC_TIME.format(item.endsAt()));
        line(out, "SUMMARY:" + escape(text.summary()));
        if (text.location() != null) {
            line(out, "LOCATION:" + escape(text.location()));
        }
        if (text.description() != null) {
            line(out, "DESCRIPTION:" + escape(text.description()));
        }
        line(out, "END:VEVENT");
    }

    /** RFC 5545 3.3.11: backslash first, then the separators, then every kind of line break as a literal \n. */
    static String escape(String value) {
        return value.replace("\\", "\\\\")
                .replace(";", "\\;")
                .replace(",", "\\,")
                .replace("\r\n", "\\n")
                .replace("\n", "\\n")
                .replace("\r", "\\n");
    }

    /** Appends one content line, folded at 75 octets (RFC 5545 3.1), and its CRLF. */
    static void line(StringBuilder out, String content) {
        int octets = 0;
        for (int i = 0; i < content.length(); ) {
            int codePoint = content.codePointAt(i);
            int size = utf8Length(codePoint);
            if (octets + size > MAX_LINE_OCTETS) {
                // The leading space of the continuation line counts towards its 75 octets.
                out.append(CRLF).append(' ');
                octets = 1;
            }
            out.appendCodePoint(codePoint);
            octets += size;
            i += Character.charCount(codePoint);
        }
        out.append(CRLF);
    }

    private static int utf8Length(int codePoint) {
        if (codePoint < 0x80) {
            return 1;
        }
        if (codePoint < 0x800) {
            return 2;
        }
        return codePoint < 0x10000 ? 3 : 4;
    }

    private static String label(CalendarItem item) {
        return LABELS.getOrDefault(item.itemType() + ":" + item.subtype(), item.subtype());
    }

    private static Text fallback(CalendarItem item) {
        return new Text(item.title(), item.description(), null);
    }

    private record Text(String summary, String description, String location) {}
}
