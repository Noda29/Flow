import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/features/calendar/data/models/calendar_item.dart';
import 'package:flow_mobile/features/calendar/presentation/calendar_screen.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/day_list.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/day_section.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/event_details_sheet.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/event_form_sheet.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../calendar_test_harness.dart';
import '../fake_calendar_api.dart';

final CalendarItem _meeting = eventOf(
  21,
  title: 'Встреча проектной группы',
  description: 'Принести ноутбук и макеты',
  startsAt: DateTime(2026, 12, 16, 14),
  endsAt: DateTime(2026, 12, 16, 15, 30),
);

/// A lesson a day from the 20th to the 31st: a long list to scroll in.
List<CalendarItem> _lateDecember() => [
  for (var day = 20; day <= 31; day++)
    lessonOf(
      100 + day,
      title: 'Занятие $day декабря',
      startsAt: DateTime(2026, 12, day, 9),
    ),
];

Future<void> _openNewForm(WidgetTester tester) async {
  await tester.tap(find.byKey(CalendarScreen.newEventButton));
  await transition(tester);
}

Future<void> _openChangeForm(WidgetTester tester, CalendarItem item) async {
  await tester.ensureVisible(find.byKey(DaySection.itemKey(item)));
  await tester.pump();
  await tester.tap(find.byKey(DaySection.itemKey(item)));
  await transition(tester);
  await tester.tap(find.byKey(EventDetailsSheet.editButton));
  await transition(tester);
  await transition(tester);
}

/// Picks [day] of the month in the date picker and keeps the time.
Future<void> _pickDay(WidgetTester tester, Key field, int day) async {
  await tester.ensureVisible(find.byKey(field));
  await tester.pump();
  await tester.tap(find.byKey(field));
  await transition(tester);
  await tester.tap(find.text('$day'));
  await tester.pump();
  await tester.tap(find.text('OK'));
  await transition(tester); // the date picker closes, the time picker opens
  await tester.tap(find.text('OK'));
  await transition(tester);
}

Future<void> _type(WidgetTester tester, Key field, String text) async {
  await tester.enterText(find.byKey(field), text);
  await tester.pump();
}

Future<void> _save(WidgetTester tester) async {
  await tester.ensureVisible(find.byKey(EventFormSheet.submitButton));
  await tester.pump();
  await tester.tap(find.byKey(EventFormSheet.submitButton));
  await settle(tester);
}

Finder _inForm(Finder finder) =>
    find.descendant(of: find.byType(EventFormSheet), matching: finder);

void main() {
  useRussianLocale();

  group('a new event', () {
    testWidgets('should_start_at_the_next_full_hour_and_last_an_hour', (
      tester,
    ) async {
      await pumpCalendar(tester, FakeCalendarApi());

      await _openNewForm(tester);

      expect(find.byType(EventFormSheet), findsOneWidget);
      expect(_inForm(find.text('Новое событие')), findsOneWidget);
      expect(find.text('16 дек. 2026, 11:00'), findsOneWidget);
      expect(find.text('16 дек. 2026, 12:00'), findsOneWidget);
    });

    testWidgets('should_start_at_nine_on_the_first_day_of_another_month', (
      tester,
    ) async {
      final api = FakeCalendarApi();
      await pumpCalendar(tester, api);
      await tester.tap(find.byKey(CalendarScreen.todayButton));
      await settle(tester);
      // Go to January.
      await tester.tap(find.byTooltip('Следующий месяц'));
      await settle(tester);

      await _openNewForm(tester);

      expect(find.text('1 янв. 2027, 09:00'), findsOneWidget);
      expect(find.text('1 янв. 2027, 10:00'), findsOneWidget);
    });

    testWidgets('should_send_the_event_and_show_it', (tester) async {
      final api = FakeCalendarApi();
      await pumpCalendar(tester, api);
      await _openNewForm(tester);

      await _type(tester, EventFormSheet.titleField, '  Консультация  ');
      await _type(tester, EventFormSheet.descriptionField, '  Кабинет 214  ');
      await _save(tester);
      await transition(tester);

      final sent = api.created.single;
      expect(sent.title, 'Консультация');
      expect(sent.description, 'Кабинет 214');
      expect(sent.startsAt, DateTime(2026, 12, 16, 11));
      expect(sent.endsAt, DateTime(2026, 12, 16, 12));
      expect(find.byType(EventFormSheet), findsNothing);
      expect(find.text('Событие добавлено'), findsOneWidget);
      expect(find.text('Консультация'), findsOneWidget);
      expect(find.text('Кабинет 214'), findsOneWidget);
      expect(find.text('Личное'), findsOneWidget);
    });

    testWidgets('should_leave_a_blank_description_out', (tester) async {
      final api = FakeCalendarApi();
      await pumpCalendar(tester, api);
      await _openNewForm(tester);

      await _type(tester, EventFormSheet.titleField, 'Без описания');
      await _type(tester, EventFormSheet.descriptionField, '   ');
      await _save(tester);

      expect(api.created.single.description, isNull);
    });

    testWidgets('should_ask_for_a_title', (tester) async {
      final api = FakeCalendarApi();
      await pumpCalendar(tester, api);
      await _openNewForm(tester);

      await _type(tester, EventFormSheet.titleField, '   ');
      await _save(tester);

      expect(find.text('Введите название'), findsOneWidget);
      expect(api.created, isEmpty);
      expect(find.byType(EventFormSheet), findsOneWidget);
    });

    testWidgets('should_keep_the_length_of_the_event_when_its_start_moves', (
      tester,
    ) async {
      await pumpCalendar(tester, FakeCalendarApi());
      await _openNewForm(tester);

      await _pickDay(tester, EventFormSheet.startField, 28);

      expect(find.text('28 дек. 2026, 11:00'), findsOneWidget);
      expect(find.text('28 дек. 2026, 12:00'), findsOneWidget);
    });

    testWidgets('should_not_move_the_start_when_the_end_is_picked', (
      tester,
    ) async {
      await pumpCalendar(tester, FakeCalendarApi());
      await _openNewForm(tester);

      await _pickDay(tester, EventFormSheet.endField, 18);

      expect(find.text('16 дек. 2026, 11:00'), findsOneWidget);
      expect(find.text('18 дек. 2026, 12:00'), findsOneWidget);
    });

    testWidgets('should_refuse_an_end_before_the_start', (tester) async {
      final api = FakeCalendarApi();
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Наоборот');
      expect(find.text('Конец не может быть раньше начала'), findsNothing);

      await _pickDay(tester, EventFormSheet.endField, 15);

      expect(find.text('Конец не может быть раньше начала'), findsOneWidget);
      await _save(tester);
      expect(api.created, isEmpty);

      // Moving the end to a later day clears the note and lets it through.
      await _pickDay(tester, EventFormSheet.endField, 17);
      expect(find.text('Конец не может быть раньше начала'), findsNothing);
      await _save(tester);
      expect(api.created, hasLength(1));
    });

    testWidgets('should_leave_the_form_unchanged_when_a_picker_is_cancelled', (
      tester,
    ) async {
      await pumpCalendar(tester, FakeCalendarApi());
      await _openNewForm(tester);

      await tester.tap(find.byKey(EventFormSheet.startField));
      await transition(tester);
      await tester.tap(find.text('Cancel'));
      await transition(tester);

      expect(find.text('16 дек. 2026, 11:00'), findsOneWidget);
      expect(find.text('16 дек. 2026, 12:00'), findsOneWidget);
    });

    testWidgets('should_cancel_without_sending_anything', (tester) async {
      final api = FakeCalendarApi();
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Передумал');

      await tester.tap(find.text('Отмена'));
      await transition(tester);

      expect(find.byType(EventFormSheet), findsNothing);
      expect(api.created, isEmpty);
      expect(find.text('Событие добавлено'), findsNothing);
    });

    testWidgets('should_show_the_month_and_the_day_of_the_new_event', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_meeting, ..._lateDecember()]);
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Выпускной вечер');

      await _pickDay(tester, EventFormSheet.startField, 22);
      await _save(tester);
      await transition(tester);
      await tester.pump(const Duration(seconds: 1));

      expect(find.text('Выпускной вечер'), findsOneWidget);
      // The day of the new event is the first on the list.
      expect(
        tester.getTopLeft(find.text('Вторник, 22 декабря')).dy,
        lessThan(170),
      );
      expect(
        tester.getTopLeft(find.text('Вторник, 22 декабря')).dy,
        greaterThan(tester.getTopLeft(find.byType(DayList)).dy - 1),
      );
    });

    testWidgets('should_go_to_the_month_of_an_event_in_another_month', (
      tester,
    ) async {
      final api = FakeCalendarApi();
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Каникулы');
      // The date picker has an arrow to the next month.
      await tester.tap(find.byKey(EventFormSheet.startField));
      await transition(tester);
      await tester.tap(find.byTooltip('Next month'));
      await transition(tester);
      await tester.tap(find.text('12'));
      await tester.pump();
      await tester.tap(find.text('OK'));
      await transition(tester);
      await tester.tap(find.text('OK'));
      await transition(tester);

      await _save(tester);
      await transition(tester);

      expect(find.text('Январь 2027'), findsOneWidget);
      expect(find.text('Каникулы'), findsOneWidget);
      expect(find.text('Вторник, 12 января'), findsOneWidget);
    });
  });

  group('when saving fails', () {
    testWidgets('should_show_a_mistake_of_the_title_under_the_field', (
      tester,
    ) async {
      final api = FakeCalendarApi()
        ..failWith(
          'createPersonalEvent',
          const ApiException(
            message: 'Ошибка валидации',
            statusCode: 400,
            fieldErrors: {'title': 'размер должен находиться в диапазоне'},
          ),
        );
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Название');

      await _save(tester);

      expect(find.text('размер должен находиться в диапазоне'), findsOneWidget);
      expect(find.text('Ошибка валидации'), findsNothing);
      expect(find.byType(EventFormSheet), findsOneWidget);

      // The note goes away when the student types, and a new try works.
      await _type(tester, EventFormSheet.titleField, 'Название короче');
      expect(find.text('размер должен находиться в диапазоне'), findsNothing);
      api.stopFailing('createPersonalEvent');
      await _save(tester);
      await transition(tester);
      expect(find.byType(EventFormSheet), findsNothing);
      expect(api.created, hasLength(2));
    });

    testWidgets('should_show_a_mistake_of_the_description_under_its_field', (
      tester,
    ) async {
      final api = FakeCalendarApi()
        ..failWith(
          'createPersonalEvent',
          const ApiException(
            message: 'Ошибка валидации',
            statusCode: 400,
            fieldErrors: {'description': 'слишком длинное описание'},
          ),
        );
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Название');

      await _save(tester);

      expect(find.text('слишком длинное описание'), findsOneWidget);
    });

    testWidgets('should_show_any_other_mistake_in_one_line', (tester) async {
      final api = FakeCalendarApi()
        ..failWith(
          'createPersonalEvent',
          const ApiException(
            message: 'Конец не может быть раньше начала',
            statusCode: 400,
            fieldErrors: {'endsAt': 'неверное время'},
          ),
        );
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Название');

      await _save(tester);

      expect(find.text('Конец не может быть раньше начала'), findsOneWidget);
      expect(find.text('неверное время'), findsNothing);
    });

    testWidgets('should_keep_what_was_typed_and_say_what_went_wrong', (
      tester,
    ) async {
      final api = FakeCalendarApi()
        ..failWith(
          'createPersonalEvent',
          const ApiException(message: 'Нет соединения с сервером'),
        );
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Важная встреча');
      await _type(tester, EventFormSheet.descriptionField, 'С подробностями');

      await _save(tester);

      expect(find.text('Нет соединения с сервером'), findsOneWidget);
      expect(find.text('Важная встреча'), findsOneWidget);
      expect(find.text('С подробностями'), findsOneWidget);
    });

    testWidgets('should_have_a_text_for_a_failure_nobody_described', (
      tester,
    ) async {
      final api = FakeCalendarApi()
        ..failWith('createPersonalEvent', Exception('boom'));
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Название');

      await _save(tester);

      expect(find.text('Не удалось сохранить событие'), findsOneWidget);
      expect(find.byType(EventFormSheet), findsOneWidget);
    });

    testWidgets('should_send_once_when_the_button_is_tapped_twice', (
      tester,
    ) async {
      final api = FakeCalendarApi();
      final gate = api.hold('createPersonalEvent');
      await pumpCalendar(tester, api);
      await _openNewForm(tester);
      await _type(tester, EventFormSheet.titleField, 'Название');

      await _save(tester);
      await tester.tap(find.byKey(EventFormSheet.submitButton));
      await settle(tester);

      expect(api.created, hasLength(1));
      // While it is on its way the form cannot be cancelled.
      await tester.tap(find.text('Отмена'));
      await settle(tester);
      expect(find.byType(EventFormSheet), findsOneWidget);

      gate.complete();
      await settle(tester);
      await transition(tester);
      expect(find.byType(EventFormSheet), findsNothing);
      expect(api.created, hasLength(1));
    });
  });

  group('changing an event', () {
    testWidgets('should_open_with_what_the_event_has', (tester) async {
      await pumpCalendar(tester, FakeCalendarApi(rows: [_meeting]));

      await _openChangeForm(tester, _meeting);

      expect(_inForm(find.text('Изменить событие')), findsOneWidget);
      expect(find.text('Встреча проектной группы'), findsWidgets);
      expect(find.text('Принести ноутбук и макеты'), findsWidgets);
      expect(find.text('16 дек. 2026, 14:00'), findsOneWidget);
      expect(find.text('16 дек. 2026, 15:30'), findsOneWidget);
    });

    testWidgets('should_save_the_changes_and_show_them', (tester) async {
      final api = FakeCalendarApi(rows: [_meeting]);
      await pumpCalendar(tester, api);
      await _openChangeForm(tester, _meeting);

      await _type(tester, EventFormSheet.titleField, 'Встреча перенесена');
      await _save(tester);
      await transition(tester);

      expect(api.updated.single.id, 21);
      expect(api.updated.single.input.title, 'Встреча перенесена');
      expect(api.updated.single.input.description, 'Принести ноутбук и макеты');
      expect(api.updated.single.input.startsAt, DateTime(2026, 12, 16, 14));
      expect(api.created, isEmpty);
      expect(find.byType(EventFormSheet), findsNothing);
      expect(find.text('Изменения сохранены'), findsOneWidget);
      expect(find.text('Встреча перенесена'), findsOneWidget);
      expect(find.text('Встреча проектной группы'), findsNothing);
    });

    testWidgets('should_clear_the_description_when_it_is_emptied', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_meeting]);
      await pumpCalendar(tester, api);
      await _openChangeForm(tester, _meeting);

      await _type(tester, EventFormSheet.descriptionField, '');
      await _save(tester);
      await transition(tester);

      expect(api.updated.single.input.description, isNull);
      expect(api.stored.single.description, isNull);
      expect(find.text('Принести ноутбук и макеты'), findsNothing);
    });

    testWidgets('should_say_so_when_the_event_was_deleted_elsewhere', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_meeting]);
      await pumpCalendar(tester, api);
      await _openChangeForm(tester, _meeting);
      api.drop(21);

      await _save(tester);

      expect(find.text('Событие 21 не найдено'), findsOneWidget);
      expect(find.byType(EventFormSheet), findsOneWidget);

      // The list under the form has forgotten the event.
      await tester.tap(find.text('Отмена'));
      await transition(tester);
      expect(find.text('Встреча проектной группы'), findsNothing);
    });
  });

  group('a phone of 360 px', () {
    testWidgets('should_keep_the_form_above_the_keyboard', (tester) async {
      await pumpCalendar(tester, FakeCalendarApi());
      await _openNewForm(tester);

      // A keyboard of about 300 logical px (the test view is in physical px).
      tester.view.viewInsets = const FakeViewPadding(bottom: 600);
      addTearDown(tester.view.resetViewInsets);
      await tester.pump();
      await tester.ensureVisible(find.byKey(EventFormSheet.submitButton));
      await tester.pump();

      expect(tester.takeException(), isNull);
      final button = tester.getRect(find.byKey(EventFormSheet.submitButton));
      expect(button.bottom, lessThanOrEqualTo(740 - 300));
    });

    testWidgets('should_fit_a_long_title_and_a_long_description', (
      tester,
    ) async {
      await pumpCalendar(tester, FakeCalendarApi());
      await _openNewForm(tester);

      await _type(
        tester,
        EventFormSheet.titleField,
        'Очень длинное название события, которое не помещается в одну строку ' *
            2,
      );
      await _type(
        tester,
        EventFormSheet.descriptionField,
        'Описаниебезпробеловвообще ' * 20,
      );

      expect(tester.takeException(), isNull);
    });
  });
}
