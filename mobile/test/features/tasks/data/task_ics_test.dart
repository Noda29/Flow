import 'package:flow_mobile/features/tasks/data/models/task_details.dart';
import 'package:flow_mobile/features/tasks/data/task_ics.dart';
import 'package:flow_mobile/features/tasks/presentation/task_links.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  final now = DateTime.utc(2026, 12, 19, 10);

  test('should_build_event_with_stable_uid_when_task_has_deadline', () {
    final ics = TaskIcs.build(
      TaskDetails(
        taskId: 7,
        title: 'Лаба; №1, срочно',
        description: 'строка1\nстрока2',
        subjectName: 'Физика',
        deadline: DateTime.utc(2026, 12, 20, 15),
      ),
      now: now,
    )!;
    expect(ics, startsWith('BEGIN:VCALENDAR\r\n'));
    expect(ics, endsWith('END:VCALENDAR\r\n'));
    expect(ics, contains('UID:task-deadline-7@flow\r\n'));
    expect(ics, contains('DTSTAMP:20261219T100000Z\r\n'));
    expect(ics, contains('DTSTART:20261220T150000Z\r\n'));
    expect(ics, contains('DTEND:20261220T150000Z\r\n'));
    expect(ics, contains(r'\;'));
    expect(ics, contains(r'строка1\nстрока2'));
  });

  test('should_return_null_when_task_has_no_deadline', () {
    expect(
      TaskIcs.build(const TaskDetails(taskId: 1, title: 't'), now: now),
      isNull,
    );
  });

  test('should_fold_long_lines_at_75_octets_when_text_is_russian', () {
    final folded = TaskIcs.foldLine('SUMMARY:${'ж' * 100}');
    for (final line in folded.split('\r\n')) {
      expect(line.codeUnits.length, lessThanOrEqualTo(76));
    }
    expect(folded.replaceAll('\r\n ', ''), 'SUMMARY:${'ж' * 100}');
  });

  test('should_find_only_http_links_when_text_has_other_schemes', () {
    final parts = splitLinks(
      'см. https://a.ru/x?y=1). и javascript:alert(1) и http://b.ru',
    );
    final links = [
      for (final p in parts)
        if (p.isLink) p.text,
    ];
    expect(links, ['https://a.ru/x?y=1', 'http://b.ru']);
    expect(parts.map((p) => p.text).join(), contains('javascript:alert(1)'));
  });

  test('should_reject_unsafe_uri_when_scheme_is_not_http', () {
    expect(safeWebUri('intent://x'), isNull);
    expect(safeWebUri('file:///etc/passwd'), isNull);
    expect(safeWebUri('https://'), isNull);
    expect(safeWebUri('HTTPS://a.ru'), isNotNull);
  });
}
