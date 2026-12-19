import 'dart:convert';

import 'models/task_details.dart';

/// One task deadline as an RFC 5545 calendar file (`.ics`), built on the phone.
///
/// Mirrors the backend export (`IcsCalendar.java`): the UID is
/// `task-deadline-<id>@flow` and a deadline is a moment (DTEND = DTSTART), so
/// importing this file and later the whole `/api/calendar/export.ics` updates
/// the same event instead of making a duplicate.
class TaskIcs {
  const TaskIcs._();

  static const String fileName = 'flow-task.ics';
  static const String mimeType = 'text/calendar';

  /// Null when the task has no deadline: there is nothing to put in a calendar.
  /// [now] is DTSTAMP (the moment of the export); pass the time of the call.
  static String? build(TaskDetails task, {required DateTime now}) {
    final deadline = task.deadline;
    if (deadline == null) return null;

    final description = task.description?.trim();
    final subject = task.subjectName;
    final lines = <String>[
      'BEGIN:VCALENDAR',
      'VERSION:2.0',
      'PRODID:-//FLOW//Task export//RU',
      'CALSCALE:GREGORIAN',
      'METHOD:PUBLISH',
      'BEGIN:VEVENT',
      'UID:task-deadline-${task.taskId}@flow',
      'DTSTAMP:${_utc(now)}',
      'DTSTART:${_utc(deadline)}',
      'DTEND:${_utc(deadline)}',
      'SUMMARY:${escapeText('Дедлайн: ${task.title}')}',
      if (description != null && description.isNotEmpty)
        'DESCRIPTION:${escapeText(description)}',
      if (subject != null && subject.isNotEmpty)
        'CATEGORIES:${escapeText(subject)}',
      'END:VEVENT',
      'END:VCALENDAR',
    ];
    return '${lines.map(foldLine).join('\r\n')}\r\n';
  }

  /// `20261220T150000Z`.
  static String _utc(DateTime value) {
    final u = value.toUtc();
    String two(int n) => n.toString().padLeft(2, '0');
    return '${u.year.toString().padLeft(4, '0')}${two(u.month)}${two(u.day)}'
        'T${two(u.hour)}${two(u.minute)}${two(u.second)}Z';
  }

  /// TEXT values (RFC 5545 3.3.11): `\`, `;` and `,` are escaped, a new line
  /// becomes `\n`.
  static String escapeText(String value) => value
      .replaceAll('\\', r'\\')
      .replaceAll(';', r'\;')
      .replaceAll(',', r'\,')
      .replaceAll('\r\n', r'\n')
      .replaceAll('\n', r'\n')
      .replaceAll('\r', r'\n');

  /// Content lines are folded at 75 octets with CRLF + space (3.1), never in
  /// the middle of a multi-byte character (Russian text is 2 bytes a letter).
  static String foldLine(String line) {
    if (utf8.encode(line).length <= 75) return line;
    final out = StringBuffer();
    var octets = 0;
    var limit = 75;
    for (final rune in line.runes) {
      final char = String.fromCharCode(rune);
      final size = utf8.encode(char).length;
      if (octets + size > limit) {
        out.write('\r\n ');
        octets = 1; // the leading space counts
        limit = 75;
      }
      out.write(char);
      octets += size;
    }
    return out.toString();
  }
}
