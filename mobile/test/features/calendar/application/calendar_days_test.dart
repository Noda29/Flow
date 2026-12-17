import 'package:flow_mobile/features/calendar/application/calendar_days.dart';
import 'package:flow_mobile/features/calendar/application/calendar_month.dart';
import 'package:flow_mobile/features/calendar/data/models/calendar_item.dart';
import 'package:flutter_test/flutter_test.dart';

import '../fake_calendar_api.dart';

void main() {
  group('CalendarMonth', () {
    test('should_know_its_first_and_last_day', () {
      final december = CalendarMonth.of(DateTime(2026, 12, 16, 10, 30));

      expect(december.first, DateTime(2026, 12));
      expect(december.last, DateTime(2026, 12, 31));
    });

    test('should_know_how_long_every_month_is', () {
      expect(CalendarMonth.of(DateTime(2026, 4)).last.day, 30);
      expect(CalendarMonth.of(DateTime(2026, 2)).last.day, 28);
      expect(CalendarMonth.of(DateTime(2028, 2)).last.day, 29);
    });

    test('should_go_to_the_next_and_the_previous_month_over_a_new_year', () {
      final december = CalendarMonth.of(DateTime(2026, 12));
      final january = CalendarMonth.of(DateTime(2027, 1));

      expect(december.next, january);
      expect(january.previous, december);
      expect(january.next, CalendarMonth.of(DateTime(2027, 2)));
    });

    test('should_say_which_days_are_in_it', () {
      final december = CalendarMonth.of(DateTime(2026, 12, 5));

      expect(december.contains(DateTime(2026, 12, 1)), isTrue);
      expect(december.contains(DateTime(2026, 12, 31, 23, 59)), isTrue);
      expect(december.contains(DateTime(2027, 1)), isFalse);
      expect(december.contains(DateTime(2025, 12, 16)), isFalse);
    });

    test('should_be_equal_when_it_is_the_same_month', () {
      final a = CalendarMonth.of(DateTime(2026, 12, 1));
      final b = CalendarMonth.of(DateTime(2026, 12, 31));

      expect(a, b);
      expect(a.hashCode, b.hashCode);
      expect({a: 1}[b], 1);
      expect(a, isNot(CalendarMonth.of(DateTime(2027, 12, 1))));
      expect(a.toString(), '2026-12');
    });
  });

  group('groupByDay', () {
    test('should_put_the_rows_of_a_day_together_in_the_order_of_the_day', () {
      final days = groupByDay([
        lessonOf(2, startsAt: DateTime(2026, 12, 16, 11)),
        lessonOf(1, startsAt: DateTime(2026, 12, 16, 9)),
        lessonOf(3, startsAt: DateTime(2026, 12, 17, 9)),
      ]);

      expect(days.map((d) => d.date), [
        DateTime(2026, 12, 16),
        DateTime(2026, 12, 17),
      ]);
      expect(days.first.items.map((i) => i.sourceId), [1, 2]);
      expect(days.last.items.map((i) => i.sourceId), [3]);
    });

    test('should_order_the_days_whatever_order_the_rows_came_in', () {
      final days = groupByDay([
        eventOf(3, startsAt: DateTime(2026, 12, 20, 9)),
        eventOf(1, startsAt: DateTime(2026, 12, 2, 9)),
        eventOf(2, startsAt: DateTime(2026, 12, 11, 9)),
      ]);

      expect(days.map((d) => d.date.day), [2, 11, 20]);
    });

    test(
      'should_keep_the_order_of_the_server_for_rows_that_start_together',
      () {
        final at = DateTime(2026, 12, 16, 9);
        final rows = [
          for (var id = 1; id <= 12; id++) eventOf(id, startsAt: at),
        ];

        final days = groupByDay(rows);

        expect(days.single.items.map((i) => i.sourceId), [
          for (var id = 1; id <= 12; id++) id,
        ]);
      },
    );

    test('should_put_a_row_on_the_day_it_starts', () {
      final days = groupByDay([
        eventOf(
          1,
          startsAt: DateTime(2026, 12, 16, 23),
          endsAt: DateTime(2026, 12, 18, 1),
        ),
      ]);

      expect(days.single.date, DateTime(2026, 12, 16));
    });

    test('should_leave_out_a_row_that_has_no_start', () {
      final days = groupByDay([
        const CalendarItem(
          kind: CalendarItemKind.event,
          sourceId: 1,
          title: 'Без начала',
        ),
        eventOf(2, startsAt: DateTime(2026, 12, 16, 9)),
      ]);

      expect(days.single.items.map((i) => i.sourceId), [2]);
    });

    test('should_give_no_days_for_no_rows', () {
      expect(groupByDay(const []), isEmpty);
    });
  });
}
