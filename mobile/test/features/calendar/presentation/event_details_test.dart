import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/features/calendar/data/models/calendar_item.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/confirm_delete_dialog.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/day_section.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/event_details_sheet.dart';
import 'package:flutter_test/flutter_test.dart';

import '../calendar_test_harness.dart';
import '../fake_calendar_api.dart';

final CalendarItem _meeting = eventOf(
  21,
  title: 'Встреча проектной группы',
  description: 'Принести ноутбук и макеты',
  startsAt: DateTime(2026, 12, 16, 14),
  endsAt: DateTime(2026, 12, 16, 15, 30),
);

final CalendarItem _lecture = lessonOf(
  3,
  title: 'История',
  startsAt: DateTime(2026, 12, 16, 9),
);

Future<void> _openDetails(WidgetTester tester, CalendarItem item) async {
  await tester.ensureVisible(find.byKey(DaySection.itemKey(item)));
  await tester.pump();
  await tester.tap(find.byKey(DaySection.itemKey(item)));
  await transition(tester);
}

Future<void> _tapDelete(WidgetTester tester) async {
  await tester.tap(find.byKey(EventDetailsSheet.deleteButton));
  await transition(tester);
}

void main() {
  useRussianLocale();

  group('deleting an event', () {
    testWidgets('should_ask_before_deleting', (tester) async {
      final api = FakeCalendarApi(rows: [_meeting]);
      await pumpCalendar(tester, api);
      await _openDetails(tester, _meeting);

      await _tapDelete(tester);

      expect(find.text('Удалить событие?'), findsOneWidget);
      expect(
        find.text('Событие «Встреча проектной группы» будет удалено.'),
        findsOneWidget,
      );
      expect(api.deleted, isEmpty);
    });

    testWidgets('should_delete_the_event_when_the_student_confirms', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_meeting, _lecture]);
      await pumpCalendar(tester, api);
      await _openDetails(tester, _meeting);
      await _tapDelete(tester);

      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);
      await settle(tester);
      await transition(tester);

      expect(api.deleted, [21]);
      expect(find.byType(EventDetailsSheet), findsNothing);
      expect(find.text('Событие удалено'), findsOneWidget);
      expect(find.text('Встреча проектной группы'), findsNothing);
      // Only that event went.
      expect(find.text('История'), findsOneWidget);
    });

    testWidgets('should_keep_the_event_when_the_student_changes_their_mind', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_meeting]);
      await pumpCalendar(tester, api);
      await _openDetails(tester, _meeting);
      await _tapDelete(tester);

      await tester.tap(find.text('Отмена'));
      await transition(tester);

      expect(api.deleted, isEmpty);
      expect(find.byType(EventDetailsSheet), findsOneWidget);
      expect(find.text('Событие удалено'), findsNothing);
    });

    testWidgets('should_say_why_it_could_not_delete_and_stay_open', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_meeting])
        ..failWith(
          'deleteEvent',
          const ApiException(
            message: 'Изменять событие может только его автор',
            statusCode: 403,
          ),
        );
      await pumpCalendar(tester, api);
      await _openDetails(tester, _meeting);
      await _tapDelete(tester);

      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);
      await settle(tester);

      expect(
        find.text('Изменять событие может только его автор'),
        findsOneWidget,
      );
      expect(find.byType(EventDetailsSheet), findsOneWidget);
      expect(find.text('Событие удалено'), findsNothing);

      // The button works again.
      api.stopFailing('deleteEvent');
      await _tapDelete(tester);
      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);
      await settle(tester);
      await transition(tester);
      expect(find.byType(EventDetailsSheet), findsNothing);
      expect(api.stored, isEmpty);
    });

    testWidgets('should_have_a_text_for_a_failure_nobody_described', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_meeting])
        ..failWith('deleteEvent', Exception('boom'));
      await pumpCalendar(tester, api);
      await _openDetails(tester, _meeting);
      await _tapDelete(tester);

      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);
      await settle(tester);

      expect(find.text('Не удалось удалить событие'), findsOneWidget);
    });

    testWidgets('should_take_an_event_deleted_elsewhere_as_deleted', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_meeting]);
      await pumpCalendar(tester, api);
      await _openDetails(tester, _meeting);
      api.drop(21);
      await _tapDelete(tester);

      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);
      await settle(tester);
      await transition(tester);

      expect(find.byType(EventDetailsSheet), findsNothing);
      expect(find.text('Событие удалено'), findsOneWidget);
      expect(find.text('Встреча проектной группы'), findsNothing);
    });

    testWidgets('should_not_delete_twice_when_tapped_twice', (tester) async {
      final api = FakeCalendarApi(rows: [_meeting]);
      final gate = api.hold('deleteEvent');
      await pumpCalendar(tester, api);
      await _openDetails(tester, _meeting);
      await _tapDelete(tester);
      await tester.tap(find.byKey(confirmDeleteButton));
      await transition(tester);
      await settle(tester);

      // The delete is on its way: the sheet shows it and the buttons wait.
      await tester.tap(find.byKey(EventDetailsSheet.deleteButton));
      await tester.pump();
      expect(find.text('Удалить событие?'), findsNothing);
      expect(api.deleted, [21]);

      gate.complete();
      await settle(tester);
      await transition(tester);
      expect(api.deleted, [21]);
      expect(find.byType(EventDetailsSheet), findsNothing);
    });
  });

  group('the way out of the details', () {
    testWidgets('should_close_without_a_message_when_nothing_was_done', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_meeting]);
      await pumpCalendar(tester, api);
      await _openDetails(tester, _meeting);

      await tester.tapAt(const Offset(10, 60));
      await transition(tester);

      expect(find.byType(EventDetailsSheet), findsNothing);
      expect(find.text('Событие удалено'), findsNothing);
      expect(find.text('Изменения сохранены'), findsNothing);
    });
  });
}
