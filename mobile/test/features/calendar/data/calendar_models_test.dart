import 'package:flow_mobile/features/calendar/data/models/calendar_item.dart';
import 'package:flow_mobile/features/calendar/data/models/event_input.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('CalendarItem.fromJson', () {
    test('should_read_an_event_with_its_description', () {
      final item = CalendarItem.fromJson({
        'itemType': 'EVENT',
        'sourceId': 12,
        'title': 'Встреча проектной группы',
        'subtype': 'PERSONAL',
        'startsAt': '2026-12-16T09:00:00Z',
        'endsAt': '2026-12-16T10:30:00Z',
        'description': 'Принести ноутбук',
      });

      expect(item.kind, CalendarItemKind.event);
      expect(item.sourceId, 12);
      expect(item.title, 'Встреча проектной группы');
      expect(item.subtype, 'PERSONAL');
      expect(
        item.startsAt!.isAtSameMomentAs(DateTime.utc(2026, 12, 16, 9)),
        isTrue,
      );
      expect(
        item.endsAt!.isAtSameMomentAs(DateTime.utc(2026, 12, 16, 10, 30)),
        isTrue,
      );
      expect(item.description, 'Принести ноутбук');
      expect(item.isEvent, isTrue);
      expect(item.isPersonalEvent, isTrue);
      expect(item.isInstant, isFalse);
    });

    test('should_keep_the_times_in_the_time_zone_of_the_phone', () {
      final item = CalendarItem.fromJson({
        'itemType': 'LESSON',
        'sourceId': 1,
        'title': 'Математика',
        'startsAt': '2026-12-16T09:00:00Z',
        'endsAt': '2026-12-16T10:30:00Z',
      });

      expect(item.startsAt!.isUtc, isFalse);
      expect(item.endsAt!.isUtc, isFalse);
    });

    test('should_read_a_lesson_without_a_description', () {
      final item = CalendarItem.fromJson({
        'itemType': 'LESSON',
        'sourceId': 3,
        'title': 'Физика',
        'subtype': 'LAB_WORK',
        'startsAt': '2026-12-16T05:00:00Z',
        'endsAt': '2026-12-16T06:30:00Z',
        'description': null,
      });

      expect(item.kind, CalendarItemKind.lesson);
      expect(item.subtype, 'LAB_WORK');
      expect(item.description, isNull);
      expect(item.isEvent, isFalse);
      expect(item.isPersonalEvent, isFalse);
    });

    test('should_see_a_deadline_as_a_moment', () {
      final item = CalendarItem.fromJson({
        'itemType': 'TASK_DEADLINE',
        'sourceId': 8,
        'title': 'Сдать отчёт',
        'subtype': 'TEACHER',
        'startsAt': '2026-12-18T17:00:00Z',
        'endsAt': '2026-12-18T17:00:00Z',
      });

      expect(item.kind, CalendarItemKind.taskDeadline);
      expect(item.isInstant, isTrue);
    });

    test('should_see_a_row_without_an_end_as_a_moment', () {
      final item = CalendarItem.fromJson({
        'itemType': 'EVENT',
        'sourceId': 9,
        'title': 'Без конца',
        'startsAt': '2026-12-18T17:00:00Z',
      });

      expect(item.endsAt, isNull);
      expect(item.isInstant, isTrue);
    });

    test('should_fill_in_what_the_server_left_out', () {
      final item = CalendarItem.fromJson(const {});

      expect(item.kind, CalendarItemKind.other);
      expect(item.sourceId, 0);
      expect(item.title, CalendarItem.untitled);
      expect(item.subtype, isNull);
      expect(item.startsAt, isNull);
      expect(item.endsAt, isNull);
      expect(item.description, isNull);
    });

    test('should_treat_a_blank_title_and_a_blank_description_as_missing', () {
      final item = CalendarItem.fromJson({
        'itemType': 'EVENT',
        'sourceId': 5,
        'title': '   ',
        'subtype': '  ',
        'description': '   ',
      });

      expect(item.title, CalendarItem.untitled);
      expect(item.subtype, isNull);
      expect(item.description, isNull);
    });

    test('should_keep_a_kind_it_does_not_know_as_other', () {
      final item = CalendarItem.fromJson({
        'itemType': 'EXAM_SESSION',
        'sourceId': 4,
        'title': 'Сессия',
        'subtype': 'WINTER',
      });

      expect(item.kind, CalendarItemKind.other);
      expect(item.subtype, 'WINTER');
    });

    test('should_ignore_numbers_that_are_not_numbers', () {
      final item = CalendarItem.fromJson({
        'itemType': 'EVENT',
        'sourceId': 'seven',
        'title': 'Событие',
        'startsAt': 'not a date',
      });

      expect(item.sourceId, 0);
      expect(item.startsAt, isNull);
    });
  });

  group('identity', () {
    test('should_tell_a_lesson_from_an_event_with_the_same_id', () {
      const lesson = CalendarItem(
        kind: CalendarItemKind.lesson,
        sourceId: 7,
        title: 'Лекция',
      );
      const event = CalendarItem(
        kind: CalendarItemKind.event,
        sourceId: 7,
        title: 'Событие',
      );

      expect(lesson.key, isNot(event.key));
    });

    test('should_let_only_a_personal_event_be_changed', () {
      CalendarItem of(CalendarItemKind kind, String? subtype) =>
          CalendarItem(kind: kind, sourceId: 1, title: 'x', subtype: subtype);

      expect(of(CalendarItemKind.event, 'PERSONAL').isPersonalEvent, isTrue);
      expect(of(CalendarItemKind.event, 'GROUP').isPersonalEvent, isFalse);
      expect(of(CalendarItemKind.event, 'COLLEGE').isPersonalEvent, isFalse);
      expect(of(CalendarItemKind.event, null).isPersonalEvent, isFalse);
      // A task of kind PERSONAL is not an event of the student.
      expect(
        of(CalendarItemKind.taskDeadline, 'PERSONAL').isPersonalEvent,
        isFalse,
      );
      expect(of(CalendarItemKind.lesson, 'PERSONAL').isPersonalEvent, isFalse);
    });

    test('should_map_every_name_of_the_server_to_its_kind', () {
      expect(CalendarItemKind.fromApi('LESSON'), CalendarItemKind.lesson);
      expect(
        CalendarItemKind.fromApi('TASK_DEADLINE'),
        CalendarItemKind.taskDeadline,
      );
      expect(CalendarItemKind.fromApi('EVENT'), CalendarItemKind.event);
      expect(CalendarItemKind.fromApi('anything'), CalendarItemKind.other);
      expect(CalendarItemKind.fromApi(null), CalendarItemKind.other);
    });
  });

  group('EventInput.toJson', () {
    test('should_send_the_instants_in_utc', () {
      final json = EventInput(
        title: 'Встреча',
        description: 'Взять паспорт',
        startsAt: DateTime(2026, 12, 16, 14),
        endsAt: DateTime(2026, 12, 16, 15, 30),
      ).toJson();

      expect(json['title'], 'Встреча');
      expect(json['description'], 'Взять паспорт');
      final starts = DateTime.parse(json['startsAt'] as String);
      final ends = DateTime.parse(json['endsAt'] as String);
      expect(starts.isUtc, isTrue);
      expect(ends.isUtc, isTrue);
      expect(starts.isAtSameMomentAs(DateTime(2026, 12, 16, 14)), isTrue);
      expect(ends.isAtSameMomentAs(DateTime(2026, 12, 16, 15, 30)), isTrue);
    });

    test('should_leave_the_description_out_when_there_is_none', () {
      final json = EventInput(
        title: 'Встреча',
        startsAt: DateTime(2026, 12, 16, 14),
        endsAt: DateTime(2026, 12, 16, 15),
      ).toJson();

      expect(json.containsKey('description'), isFalse);
    });
  });
}
