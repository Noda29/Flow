import 'package:intl/intl.dart';

import '../../../core/theme/app_colors.dart';
import '../application/calendar_month.dart';
import '../data/models/calendar_item.dart';

String _capitalize(String text) =>
    text.isEmpty ? text : text[0].toUpperCase() + text.substring(1);

bool _sameDay(DateTime a, DateTime b) =>
    a.year == b.year && a.month == b.month && a.day == b.day;

/// `Декабрь 2026`: the title of the month bar.
String formatMonthTitle(CalendarMonth month) =>
    _capitalize(DateFormat('LLLL y').format(month.first));

/// `Среда, 16 декабря`: the header of a day.
String formatDayTitle(DateTime day) =>
    _capitalize(DateFormat('EEEE, d MMMM').format(day));

/// `14:00`.
String formatClock(DateTime time) => DateFormat.Hm().format(time);

/// `16 дек. 2026, 14:00`: the value of a date field of the form.
String formatDateTime(DateTime time) =>
    DateFormat('d MMM y, HH:mm').format(time);

/// When a row happens, short (its day is the header above it): `14:00` for a
/// deadline, `14:00 – 15:30`, and `23:00 – 18 дек., 01:00` when it ends on
/// another day. Nothing for a row without a start.
String formatWhen(CalendarItem item) {
  final start = item.startsAt;
  final end = item.endsAt;
  if (start == null) return '';
  if (item.isInstant || end == null) return formatClock(start);
  if (_sameDay(start, end)) {
    return '${formatClock(start)} – ${formatClock(end)}';
  }
  return '${formatClock(start)} – ${DateFormat('d MMM').format(end)}, '
      '${formatClock(end)}';
}

/// When a row happens, in full, for its details: `среда, 16 декабря 2026,
/// 14:00 – 15:30`.
String formatWhenLong(CalendarItem item) {
  final start = item.startsAt;
  final end = item.endsAt;
  if (start == null) return '';
  final day = DateFormat('EEEE, d MMMM y').format(start);
  if (item.isInstant || end == null) return '$day, ${formatClock(start)}';
  if (_sameDay(start, end)) {
    return '$day, ${formatClock(start)} – ${formatClock(end)}';
  }
  final full = DateFormat('d MMMM y, HH:mm');
  return '${full.format(start)} – ${full.format(end)}';
}

/// The pill of a row: the type of a lesson, «Дедлайн» for a task, who an
/// event is for.
String kindLabel(CalendarItem item) => switch (item.kind) {
  CalendarItemKind.lesson =>
    item.subtype == null
        ? 'Занятие'
        : EntityStyles.lessonTypeOf(item.subtype).label,
  CalendarItemKind.taskDeadline => 'Дедлайн',
  CalendarItemKind.event => switch (item.subtype) {
    CalendarItem.personalScope => 'Личное',
    CalendarItem.groupScope => 'Для группы',
    CalendarItem.collegeScope => 'Событие колледжа',
    _ => 'Событие',
  },
  CalendarItemKind.other => item.subtype ?? 'Событие',
};

/// Violet for a lesson and an event, red for a deadline, green for an event
/// of the college (design-system.md).
FlowTone kindTone(CalendarItem item) =>
    EntityStyles.calendarItemTone(item.kind.apiName, item.subtype);
