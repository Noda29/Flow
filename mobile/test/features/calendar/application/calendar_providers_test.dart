import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/features/calendar/application/calendar_days.dart';
import 'package:flow_mobile/features/calendar/application/calendar_month.dart';
import 'package:flow_mobile/features/calendar/application/calendar_providers.dart';
import 'package:flow_mobile/features/calendar/data/models/event_input.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';

import '../calendar_test_harness.dart';
import '../fake_calendar_api.dart';

final CalendarMonth _december = CalendarMonth.of(DateTime(2026, 12));

/// Keeps the (autoDispose) month alive and waits for its first answer.
Future<List<CalendarDay>> _load(
  ProviderContainer container, [
  CalendarMonth? month,
]) {
  final shown = month ?? _december;
  container.listen(calendarMonthProvider(shown), (_, _) {});
  return container.read(calendarMonthProvider(shown).future);
}

EventInput _input({String title = 'Встреча', String? description}) =>
    EventInput(
      title: title,
      description: description,
      startsAt: DateTime(2026, 12, 20, 14),
      endsAt: DateTime(2026, 12, 20, 15),
    );

void main() {
  group('the month', () {
    test('should_ask_for_the_first_and_the_last_day_of_the_month', () async {
      final api = FakeCalendarApi();
      final container = containerFor(api);

      await _load(container);

      expect(api.itemCalls, [
        (from: DateTime(2026, 12), to: DateTime(2026, 12, 31)),
      ]);
    });

    test('should_group_what_is_on_by_day', () async {
      final api = FakeCalendarApi(
        rows: [
          lessonOf(1, startsAt: DateTime(2026, 12, 16, 9)),
          eventOf(2, startsAt: DateTime(2026, 12, 16, 18)),
          deadlineOf(3, at: DateTime(2026, 12, 18, 23, 59)),
          lessonOf(4, startsAt: DateTime(2027, 1, 12, 9)),
        ],
      );
      final container = containerFor(api);

      final days = await _load(container);

      expect(days.map((d) => d.date.day), [16, 18]);
      expect(days.first.items.map((i) => i.sourceId), [1, 2]);
    });

    test('should_load_an_empty_month_as_no_days', () async {
      final container = containerFor(FakeCalendarApi());

      expect(await _load(container), isEmpty);
    });

    test('should_keep_the_error_of_a_month_that_failed', () async {
      final api = FakeCalendarApi()
        ..failWith('items', const ApiException(message: 'Нет связи'));
      final container = containerFor(api);

      await expectLater(_load(container), throwsA(isA<ApiException>()));

      expect(container.read(calendarMonthProvider(_december)).hasError, isTrue);
      // No second try on its own: the screen offers «Повторить».
      expect(api.itemCalls, hasLength(1));
    });

    test('should_load_each_month_by_itself', () async {
      final api = FakeCalendarApi(
        rows: [
          lessonOf(1, startsAt: DateTime(2026, 12, 16, 9)),
          lessonOf(2, startsAt: DateTime(2027, 1, 12, 9)),
        ],
      );
      final container = containerFor(api);

      final january = await _load(container, _december.next);

      expect(january.single.items.single.sourceId, 2);
      expect(api.itemCalls.single.from, DateTime(2027, 1));
      expect(api.itemCalls.single.to, DateTime(2027, 1, 31));
    });
  });

  group('the month on screen', () {
    test('should_open_on_the_month_that_has_today_in_it', () {
      final container = containerFor(
        FakeCalendarApi(),
        now: DateTime(2027, 2, 28, 23, 30),
      );
      container.listen(visibleMonthProvider, (_, _) {});

      expect(
        container.read(visibleMonthProvider),
        CalendarMonth.of(DateTime(2027, 2)),
      );
    });

    test('should_move_to_the_next_and_the_previous_month', () {
      final container = containerFor(FakeCalendarApi());
      container.listen(visibleMonthProvider, (_, _) {});
      final notifier = container.read(visibleMonthProvider.notifier);

      notifier.next();
      expect(container.read(visibleMonthProvider), _december.next);
      notifier.next();
      expect(
        container.read(visibleMonthProvider),
        CalendarMonth.of(DateTime(2027, 2)),
      );
      notifier.previous();
      notifier.previous();
      notifier.previous();
      expect(
        container.read(visibleMonthProvider),
        CalendarMonth.of(DateTime(2026, 11)),
      );
    });

    test('should_show_any_month_it_is_told_to', () {
      final container = containerFor(FakeCalendarApi());
      container.listen(visibleMonthProvider, (_, _) {});

      container
          .read(visibleMonthProvider.notifier)
          .show(CalendarMonth.of(DateTime(2025, 6)));

      expect(
        container.read(visibleMonthProvider),
        CalendarMonth.of(DateTime(2025, 6)),
      );
    });
  });

  group('creating an event', () {
    test('should_send_the_event_and_read_the_month_again', () async {
      final api = FakeCalendarApi();
      final container = containerFor(api);
      expect(await _load(container), isEmpty);

      await container.read(calendarActionsProvider).create(_input());

      expect(api.created.single.title, 'Встреча');
      final days = await container.read(
        calendarMonthProvider(_december).future,
      );
      expect(days.single.items.single.title, 'Встреча');
      expect(api.itemCalls, hasLength(2));
    });

    test('should_not_read_again_when_the_server_refuses', () async {
      final api = FakeCalendarApi()
        ..failWith(
          'createPersonalEvent',
          const ApiException(message: 'Ошибка', statusCode: 400),
        );
      final container = containerFor(api);
      await _load(container);

      await expectLater(
        container.read(calendarActionsProvider).create(_input()),
        throwsA(isA<ApiException>()),
      );

      expect(api.itemCalls, hasLength(1));
    });
  });

  group('changing an event', () {
    test('should_send_the_new_values_and_read_the_month_again', () async {
      final api = FakeCalendarApi(
        rows: [
          eventOf(7, title: 'Старое', startsAt: DateTime(2026, 12, 20, 14)),
        ],
      );
      final container = containerFor(api);
      await _load(container);

      await container
          .read(calendarActionsProvider)
          .update(7, _input(title: 'Новое'));

      expect(api.updated.single.id, 7);
      final days = await container.read(
        calendarMonthProvider(_december).future,
      );
      expect(days.single.items.single.title, 'Новое');
    });

    test('should_forget_an_event_that_is_gone_and_pass_the_error_on', () async {
      final api = FakeCalendarApi(
        rows: [eventOf(7, startsAt: DateTime(2026, 12, 20, 14))],
      );
      final container = containerFor(api);
      expect((await _load(container)).single.items, hasLength(1));
      api.drop(7);

      await expectLater(
        container.read(calendarActionsProvider).update(7, _input()),
        throwsA(isA<ApiException>().having((e) => e.isNotFound, 'nf', isTrue)),
      );

      final days = await container.read(
        calendarMonthProvider(_december).future,
      );
      expect(days, isEmpty);
    });

    test(
      'should_leave_the_month_as_it_is_when_the_error_is_another_one',
      () async {
        final api = FakeCalendarApi(
          rows: [eventOf(7, startsAt: DateTime(2026, 12, 20, 14))],
        )..failWith('updateEvent', const ApiException(message: 'Нет связи'));
        final container = containerFor(api);
        await _load(container);

        await expectLater(
          container.read(calendarActionsProvider).update(7, _input()),
          throwsA(isA<ApiException>()),
        );

        expect(api.itemCalls, hasLength(1));
      },
    );
  });

  group('deleting an event', () {
    test('should_delete_it_and_read_the_month_again', () async {
      final api = FakeCalendarApi(
        rows: [eventOf(7, startsAt: DateTime(2026, 12, 20, 14))],
      );
      final container = containerFor(api);
      await _load(container);

      await container.read(calendarActionsProvider).delete(7);

      expect(api.deleted, [7]);
      final days = await container.read(
        calendarMonthProvider(_december).future,
      );
      expect(days, isEmpty);
    });

    test('should_take_an_event_that_is_gone_already_as_deleted', () async {
      final api = FakeCalendarApi(
        rows: [eventOf(7, startsAt: DateTime(2026, 12, 20, 14))],
      );
      final container = containerFor(api);
      await _load(container);
      api.drop(7);

      await container.read(calendarActionsProvider).delete(7);

      final days = await container.read(
        calendarMonthProvider(_december).future,
      );
      expect(days, isEmpty);
    });

    test('should_pass_on_any_other_error', () async {
      final api =
          FakeCalendarApi(
            rows: [eventOf(7, startsAt: DateTime(2026, 12, 20, 14))],
          )..failWith(
            'deleteEvent',
            const ApiException(message: 'Нельзя', statusCode: 403),
          );
      final container = containerFor(api);
      await _load(container);

      await expectLater(
        container.read(calendarActionsProvider).delete(7),
        throwsA(
          isA<ApiException>().having((e) => e.isForbidden, 'forbidden', isTrue),
        ),
      );

      expect(api.stored, hasLength(1));
      expect(api.itemCalls, hasLength(1));
    });
  });
}
