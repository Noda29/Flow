import 'package:flow_mobile/core/theme/app_colors.dart';
import 'package:flow_mobile/features/calendar/application/calendar_month.dart';
import 'package:flow_mobile/features/calendar/data/models/calendar_item.dart';
import 'package:flow_mobile/features/calendar/presentation/calendar_format.dart';
import 'package:flutter_test/flutter_test.dart';

import '../calendar_test_harness.dart';
import '../fake_calendar_api.dart';

void main() {
  useRussianLocale();

  group('dates', () {
    test('should_write_the_month_with_a_capital_letter_and_the_year', () {
      expect(
        formatMonthTitle(CalendarMonth.of(DateTime(2026, 12))),
        'Декабрь 2026',
      );
      expect(
        formatMonthTitle(CalendarMonth.of(DateTime(2027, 1, 31))),
        'Январь 2027',
      );
      expect(
        formatMonthTitle(CalendarMonth.of(DateTime(2027, 3))),
        'Март 2027',
      );
    });

    test('should_write_a_day_with_its_weekday', () {
      expect(formatDayTitle(DateTime(2026, 12, 16)), 'Среда, 16 декабря');
      expect(formatDayTitle(DateTime(2026, 12, 18)), 'Пятница, 18 декабря');
      expect(formatDayTitle(DateTime(2027, 1, 3)), 'Воскресенье, 3 января');
    });

    test('should_write_the_clock_with_two_digits', () {
      expect(formatClock(DateTime(2026, 12, 16, 9, 5)), '09:05');
      expect(formatClock(DateTime(2026, 12, 16, 23, 59)), '23:59');
    });

    test('should_write_a_moment_for_a_field_of_the_form', () {
      expect(formatDateTime(DateTime(2026, 12, 16, 14)), '16 дек. 2026, 14:00');
    });
  });

  group('when a row happens', () {
    test('should_give_the_hours_of_a_lesson', () {
      final lesson = lessonOf(
        1,
        startsAt: DateTime(2026, 12, 16, 9),
        endsAt: DateTime(2026, 12, 16, 10, 30),
      );

      expect(formatWhen(lesson), '09:00 – 10:30');
      expect(formatWhenLong(lesson), 'среда, 16 декабря 2026, 09:00 – 10:30');
    });

    test('should_give_one_time_for_a_deadline', () {
      final deadline = deadlineOf(1, at: DateTime(2026, 12, 18, 23, 59));

      expect(formatWhen(deadline), '23:59');
      expect(formatWhenLong(deadline), 'пятница, 18 декабря 2026, 23:59');
    });

    test('should_give_the_day_of_the_end_when_it_is_another_day', () {
      final event = eventOf(
        1,
        startsAt: DateTime(2026, 12, 16, 23),
        endsAt: DateTime(2026, 12, 18, 1),
      );

      expect(formatWhen(event), '23:00 – 18 дек., 01:00');
      expect(
        formatWhenLong(event),
        '16 декабря 2026, 23:00 – 18 декабря 2026, 01:00',
      );
    });

    test('should_give_nothing_for_a_row_without_a_start', () {
      const row = CalendarItem(
        kind: CalendarItemKind.event,
        sourceId: 1,
        title: 'Без начала',
      );

      expect(formatWhen(row), '');
      expect(formatWhenLong(row), '');
    });
  });

  group('the kind of a row', () {
    final at = DateTime(2026, 12, 16, 9);

    test('should_name_the_type_of_a_lesson', () {
      expect(kindLabel(lessonOf(1, type: 'LECTURE', startsAt: at)), 'Лекция');
      expect(
        kindLabel(lessonOf(1, type: 'PRACTICE', startsAt: at)),
        'Практика',
      );
      expect(
        kindLabel(lessonOf(1, type: 'LAB_WORK', startsAt: at)),
        'Лабораторная',
      );
      expect(kindLabel(lessonOf(1, type: 'EXAM', startsAt: at)), 'Экзамен');
      expect(kindLabel(lessonOf(1, type: null, startsAt: at)), 'Занятие');
    });

    test('should_show_a_lesson_type_it_does_not_know_as_it_is', () {
      expect(kindLabel(lessonOf(1, type: 'SEMINAR', startsAt: at)), 'SEMINAR');
    });

    test('should_call_every_task_a_deadline', () {
      expect(kindLabel(deadlineOf(1, kind: 'PERSONAL', at: at)), 'Дедлайн');
      expect(kindLabel(deadlineOf(1, kind: 'TEACHER', at: at)), 'Дедлайн');
      expect(kindLabel(deadlineOf(1, kind: 'GROUP', at: at)), 'Дедлайн');
    });

    test('should_say_who_an_event_is_for', () {
      expect(kindLabel(eventOf(1, scope: 'PERSONAL', startsAt: at)), 'Личное');
      expect(kindLabel(eventOf(1, scope: 'GROUP', startsAt: at)), 'Для группы');
      expect(
        kindLabel(eventOf(1, scope: 'COLLEGE', startsAt: at)),
        'Событие колледжа',
      );
      expect(kindLabel(eventOf(1, scope: 'OTHER', startsAt: at)), 'Событие');
    });

    test('should_label_a_kind_it_does_not_know_with_its_own_subtype', () {
      const row = CalendarItem(
        kind: CalendarItemKind.other,
        sourceId: 1,
        title: 'x',
        subtype: 'WINTER',
      );
      const bare = CalendarItem(
        kind: CalendarItemKind.other,
        sourceId: 1,
        title: 'x',
      );

      expect(kindLabel(row), 'WINTER');
      expect(kindLabel(bare), 'Событие');
    });

    test(
      'should_colour_a_deadline_red_a_college_event_green_the_rest_violet',
      () {
        expect(kindTone(deadlineOf(1, at: at)), FlowTone.red);
        expect(
          kindTone(eventOf(1, scope: 'COLLEGE', startsAt: at)),
          FlowTone.green,
        );
        expect(
          kindTone(eventOf(1, scope: 'PERSONAL', startsAt: at)),
          FlowTone.violet,
        );
        expect(
          kindTone(eventOf(1, scope: 'GROUP', startsAt: at)),
          FlowTone.violet,
        );
        expect(kindTone(lessonOf(1, startsAt: at)), FlowTone.violet);
        expect(
          kindTone(lessonOf(1, type: 'EXAM', startsAt: at)),
          FlowTone.violet,
        );
      },
    );
  });
}
