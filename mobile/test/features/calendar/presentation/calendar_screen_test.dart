import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/calendar/data/models/calendar_item.dart';
import 'package:flow_mobile/features/calendar/presentation/calendar_screen.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/day_list.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/day_section.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/event_details_sheet.dart';
import 'package:flow_mobile/features/calendar/presentation/widgets/month_bar.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../calendar_test_harness.dart';
import '../fake_calendar_api.dart';

/// Ten quiet days before today, so that today is far down the list.
List<CalendarItem> _earlierDays() => [
  for (var day = 1; day <= 10; day++)
    lessonOf(
      day,
      title: 'Раннее занятие $day',
      startsAt: DateTime(2026, 12, day, 9),
    ),
];

final CalendarItem _history = lessonOf(
  20,
  title: 'История',
  startsAt: DateTime(2026, 12, 16, 9),
);
final CalendarItem _meeting = eventOf(
  21,
  title: 'Встреча проектной группы',
  description: 'Принести ноутбук и макеты',
  startsAt: DateTime(2026, 12, 16, 14),
  endsAt: DateTime(2026, 12, 16, 15, 30),
);
final CalendarItem _report = deadlineOf(
  22,
  title: 'Сдать отчёт',
  at: DateTime(2026, 12, 18, 23, 59),
);
final CalendarItem _collegeDay = eventOf(
  23,
  title: 'День колледжа',
  scope: 'COLLEGE',
  description: 'Актовый зал, начало в двенадцать',
  startsAt: DateTime(2026, 12, 22, 12),
);
final CalendarItem _groupMeeting = eventOf(
  24,
  title: 'Собрание группы',
  scope: 'GROUP',
  startsAt: DateTime(2026, 12, 24, 15),
);

/// A busy December with today, the 16th, in the middle.
List<CalendarItem> _busyRows() => [
  ..._earlierDays(),
  _history,
  _meeting,
  _report,
  _collegeDay,
  _groupMeeting,
];

FakeCalendarApi _busyDecember() => FakeCalendarApi(rows: _busyRows());

/// A lesson on each of the days from [from] to [to] of December.
List<CalendarItem> _lessonsOn(int from, int to, {int firstId = 100}) => [
  for (var day = from; day <= to; day++)
    lessonOf(
      firstId + day,
      title: 'Занятие $day декабря',
      startsAt: DateTime(2026, 12, day, 13),
    ),
];

double _top(WidgetTester tester, String text) =>
    tester.getTopLeft(find.text(text)).dy;

Finder _card(CalendarItem item) => find.byKey(DaySection.itemKey(item));

/// Lets an animated scroll run to its end: the frame that starts it, the
/// first frame of its ticker (time 0) and then the time it takes.
Future<void> _finishScrolling(WidgetTester tester) async {
  await tester.pump();
  await tester.pump();
  await tester.pump(const Duration(seconds: 1));
}

Future<void> _open(WidgetTester tester, CalendarItem item) async {
  await tester.ensureVisible(_card(item));
  await tester.pump();
  await tester.tap(_card(item));
  await transition(tester);
}

void main() {
  useRussianLocale();

  group('the month, day by day', () {
    testWidgets('should_show_the_days_of_the_month_with_their_rows', (
      tester,
    ) async {
      await pumpCalendar(tester, _busyDecember());

      expect(find.text('Декабрь 2026'), findsOneWidget);
      expect(find.text('Среда, 16 декабря'), findsOneWidget);
      expect(find.text('Пятница, 18 декабря'), findsOneWidget);
      expect(find.text('Вторник, 22 декабря'), findsOneWidget);
      expect(find.text('Четверг, 24 декабря'), findsOneWidget);
      expect(find.text('История'), findsOneWidget);
      expect(find.text('Встреча проектной группы'), findsOneWidget);
      expect(find.text('Сдать отчёт'), findsOneWidget);
      // A day with nothing on is not listed.
      expect(find.text('Четверг, 17 декабря'), findsNothing);
    });

    testWidgets('should_ask_for_the_whole_current_month', (tester) async {
      final api = _busyDecember();
      await pumpCalendar(tester, api);

      expect(api.itemCalls, [
        (from: DateTime(2026, 12), to: DateTime(2026, 12, 31)),
      ]);
    });

    testWidgets('should_label_each_row_with_its_kind', (tester) async {
      await pumpCalendar(tester, _busyDecember());

      expect(find.text('Лекция'), findsWidgets);
      expect(find.text('Личное'), findsOneWidget);
      expect(find.text('Дедлайн'), findsOneWidget);
      expect(find.text('Событие колледжа'), findsOneWidget);
      expect(find.text('Для группы'), findsOneWidget);
    });

    testWidgets('should_tell_when_each_row_happens', (tester) async {
      await pumpCalendar(tester, _busyDecember());

      expect(find.text('09:00 – 10:30'), findsWidgets);
      expect(find.text('14:00 – 15:30'), findsOneWidget);
      // A deadline is a moment.
      expect(find.text('23:59'), findsOneWidget);
    });

    testWidgets('should_start_the_description_under_the_title', (tester) async {
      await pumpCalendar(tester, _busyDecember());

      expect(find.text('Принести ноутбук и макеты'), findsOneWidget);
      expect(find.text('Актовый зал, начало в двенадцать'), findsOneWidget);
    });

    testWidgets('should_mark_today_and_only_today', (tester) async {
      await pumpCalendar(tester, _busyDecember());

      final today = tester
          .widgetList<DaySection>(find.byType(DaySection))
          .where((section) => section.isToday)
          .single;
      expect(today.day.date, DateTime(2026, 12, 16));
    });

    testWidgets('should_mark_nothing_in_a_month_that_has_no_today', (
      tester,
    ) async {
      final api = FakeCalendarApi(
        rows: [lessonOf(1, startsAt: DateTime(2027, 1, 12, 9))],
      );
      await pumpCalendar(tester, api);
      await tester.tap(find.byKey(MonthBar.nextButton));
      await settle(tester);

      expect(
        tester
            .widgetList<DaySection>(find.byType(DaySection))
            .where((section) => section.isToday),
        isEmpty,
      );
    });
  });

  group('opening on today', () {
    testWidgets('should_bring_today_to_the_top_of_the_list', (tester) async {
      await pumpCalendar(tester, _busyDecember());

      expect(_top(tester, 'Среда, 16 декабря'), lessThan(170));
      // The quiet days before it are above the list.
      expect(
        _top(tester, 'Вторник, 1 декабря'),
        lessThan(tester.getTopLeft(find.byType(DayList)).dy),
      );
    });

    testWidgets('should_go_to_the_next_day_that_has_something_on', (
      tester,
    ) async {
      // Nothing on the 16th: the 18th is the first stop (and enough days
      // follow it for the list to scroll that far).
      final api = FakeCalendarApi(
        rows: [..._earlierDays(), _report, ..._lessonsOn(20, 31)],
      );
      await pumpCalendar(tester, api);

      expect(_top(tester, 'Пятница, 18 декабря'), lessThan(170));
    });

    testWidgets('should_stop_at_the_last_day_when_nothing_is_later', (
      tester,
    ) async {
      final api = FakeCalendarApi(
        rows: [
          ..._earlierDays(),
          lessonOf(
            41,
            title: 'Прошлое занятие',
            startsAt: DateTime(2026, 12, 12, 9),
          ),
        ],
      );
      await pumpCalendar(tester, api);

      // The list ends with it: it is on screen, the days before are not.
      final listTop = tester.getTopLeft(find.byType(DayList)).dy;
      expect(_top(tester, 'Суббота, 12 декабря'), greaterThan(listTop));
      expect(_top(tester, 'Суббота, 12 декабря'), lessThan(740));
      expect(_top(tester, 'Вторник, 1 декабря'), lessThan(listTop));
    });
  });

  group('other months', () {
    FakeCalendarApi withJanuary() => FakeCalendarApi(
      rows: [
        ..._busyRows(),
        lessonOf(
          30,
          title: 'Январское занятие',
          startsAt: DateTime(2027, 1, 12, 9),
        ),
        lessonOf(
          31,
          title: 'Занятие третьего января',
          startsAt: DateTime(2027, 1, 3, 9),
        ),
      ],
    );

    testWidgets('should_go_to_the_next_month_from_its_first_day', (
      tester,
    ) async {
      final api = withJanuary();
      await pumpCalendar(tester, api);

      await tester.tap(find.byKey(MonthBar.nextButton));
      await settle(tester);

      expect(find.text('Январь 2027'), findsOneWidget);
      expect(find.text('Январское занятие'), findsOneWidget);
      expect(find.text('Раннее занятие 1'), findsNothing);
      expect(api.itemCalls.last, (
        from: DateTime(2027, 1),
        to: DateTime(2027, 1, 31),
      ));
      expect(_top(tester, 'Воскресенье, 3 января'), lessThan(170));
    });

    testWidgets('should_come_back_to_the_month_of_today_at_today', (
      tester,
    ) async {
      await pumpCalendar(tester, withJanuary());
      await tester.tap(find.byKey(MonthBar.nextButton));
      await settle(tester);

      await tester.tap(find.byKey(MonthBar.previousButton));
      await settle(tester);

      expect(find.text('Декабрь 2026'), findsOneWidget);
      expect(_top(tester, 'Среда, 16 декабря'), lessThan(170));
    });

    testWidgets('should_go_back_to_a_month_before_this_one', (tester) async {
      final api = FakeCalendarApi(
        rows: [
          lessonOf(
            50,
            title: 'Ноябрьское занятие',
            startsAt: DateTime(2026, 11, 5, 9),
          ),
        ],
      );
      await pumpCalendar(tester, api);

      await tester.tap(find.byKey(MonthBar.previousButton));
      await settle(tester);

      expect(find.text('Ноябрь 2026'), findsOneWidget);
      expect(find.text('Ноябрьское занятие'), findsOneWidget);
    });

    testWidgets('should_jump_to_today_from_another_month', (tester) async {
      await pumpCalendar(tester, withJanuary());
      await tester.tap(find.byKey(MonthBar.nextButton));
      await settle(tester);
      await tester.tap(find.byKey(MonthBar.nextButton));
      await settle(tester);
      expect(find.text('Февраль 2027'), findsOneWidget);

      await tester.tap(find.byKey(CalendarScreen.todayButton));
      await settle(tester);

      expect(find.text('Декабрь 2026'), findsOneWidget);
      expect(_top(tester, 'Среда, 16 декабря'), lessThan(170));
    });

    testWidgets('should_bring_today_back_into_view_in_the_same_month', (
      tester,
    ) async {
      await pumpCalendar(tester, _busyDecember());
      await tester.drag(
        find.byType(SingleChildScrollView).first,
        const Offset(0, 900),
      );
      await tester.pump();
      expect(_top(tester, 'Среда, 16 декабря'), greaterThan(700));

      await tester.tap(find.byKey(CalendarScreen.todayButton));
      await _finishScrolling(tester);

      expect(_top(tester, 'Среда, 16 декабря'), lessThan(170));
    });

    testWidgets('should_bring_today_back_a_second_time_too', (tester) async {
      await pumpCalendar(tester, _busyDecember());
      for (var round = 0; round < 2; round++) {
        await tester.drag(
          find.byType(SingleChildScrollView).first,
          const Offset(0, 900),
        );
        await tester.pump();

        await tester.tap(find.byKey(CalendarScreen.todayButton));
        await _finishScrolling(tester);

        expect(_top(tester, 'Среда, 16 декабря'), lessThan(170));
      }
    });
  });

  group('loading, empty and error', () {
    testWidgets('should_show_a_placeholder_while_the_month_loads', (
      tester,
    ) async {
      final api = _busyDecember();
      final gate = api.hold('items');
      await pumpCalendar(tester, api);

      expect(find.byType(Skeleton), findsWidgets);
      expect(find.text('История'), findsNothing);

      gate.complete();
      await settle(tester);

      expect(find.byType(Skeleton), findsNothing);
      expect(find.text('История'), findsOneWidget);
    });

    testWidgets('should_say_so_when_nothing_is_on_this_month', (tester) async {
      await pumpCalendar(tester, FakeCalendarApi());

      expect(find.text('В этом месяце событий нет'), findsOneWidget);
      expect(
        find.text('Добавьте событие или выберите другой месяц.'),
        findsOneWidget,
      );
      // The month can still be changed and an event added.
      expect(find.byKey(MonthBar.nextButton), findsOneWidget);
      expect(find.byKey(CalendarScreen.newEventButton), findsOneWidget);
    });

    testWidgets('should_show_the_error_and_read_again_on_retry', (
      tester,
    ) async {
      final api = _busyDecember()
        ..failWith(
          'items',
          const ApiException(message: 'Нет связи с сервером'),
        );
      await pumpCalendar(tester, api);

      expect(find.text('Нет связи с сервером'), findsOneWidget);
      expect(find.text('История'), findsNothing);

      api.stopFailing('items');
      await tester.tap(find.text('Повторить'));
      await settle(tester);

      expect(find.text('Нет связи с сервером'), findsNothing);
      expect(find.text('История'), findsOneWidget);
    });

    testWidgets('should_show_the_error_of_a_month_after_going_to_it', (
      tester,
    ) async {
      final api = _busyDecember();
      await pumpCalendar(tester, api);
      api.failWith('items', const ApiException(message: 'Нет связи'));

      await tester.tap(find.byKey(MonthBar.nextButton));
      await settle(tester);

      expect(find.text('Январь 2027'), findsOneWidget);
      expect(find.text('Нет связи'), findsOneWidget);
    });
  });

  group('pull to refresh', () {
    testWidgets('should_read_the_month_again', (tester) async {
      final api = FakeCalendarApi(rows: [_history]);
      await pumpCalendar(tester, api);
      api.add(
        lessonOf(
          60,
          title: 'Новое занятие',
          startsAt: DateTime(2026, 12, 17, 9),
        ),
      );

      await tester.fling(
        find.byType(SingleChildScrollView).first,
        const Offset(0, 400),
        1000,
      );
      await tester.pump();
      await tester.pump(const Duration(seconds: 1));
      await settle(tester);

      expect(find.text('Новое занятие'), findsOneWidget);
      expect(find.text('История'), findsOneWidget);
      expect(api.itemCalls, hasLength(2));
    });

    testWidgets('should_say_when_it_fails_and_keep_the_rows', (tester) async {
      final api = FakeCalendarApi(rows: [_history]);
      await pumpCalendar(tester, api);
      api.failWith('items', const ApiException(message: 'Нет связи'));

      await tester.fling(
        find.byType(SingleChildScrollView).first,
        const Offset(0, 400),
        1000,
      );
      await tester.pump();
      await tester.pump(const Duration(seconds: 1));
      await settle(tester);

      expect(find.text('Нет связи'), findsOneWidget);
      expect(find.text('История'), findsOneWidget);
    });
  });

  group('messages', () {
    testWidgets('should_not_cover_the_new_event_button_inside_the_app_tabs', (
      tester,
    ) async {
      final api = FakeCalendarApi(rows: [_history]);
      // As in the app: the Scaffold of the tabs holds the calendar's Scaffold.
      await pumpCalendar(
        tester,
        api,
        home: const Scaffold(
          body: CalendarScreen(),
          bottomNavigationBar: SizedBox(height: 80),
        ),
      );
      api.failWith('items', const ApiException(message: 'Нет связи'));

      await tester.fling(
        find.byType(SingleChildScrollView).first,
        const Offset(0, 400),
        1000,
      );
      await tester.pump();
      await tester.pump(const Duration(seconds: 1));
      await settle(tester);
      await tester.pump(const Duration(seconds: 1)); // the message slides in

      expect(find.text('Нет связи'), findsOneWidget);
      final message = tester.getRect(find.byType(SnackBar));
      final button = tester.getRect(find.byKey(CalendarScreen.newEventButton));
      expect(message.overlaps(button), isFalse);
    });
  });

  group('a row in full', () {
    testWidgets('should_tell_a_screen_reader_that_a_row_is_a_button', (
      tester,
    ) async {
      final semantics = tester.ensureSemantics();
      await pumpCalendar(tester, _busyDecember());

      expect(
        tester.getSemantics(_card(_meeting)),
        isSemantics(isButton: true, hasTapAction: true),
      );
      semantics.dispose();
    });

    testWidgets('should_show_a_lesson_without_a_description_or_buttons', (
      tester,
    ) async {
      await pumpCalendar(tester, _busyDecember());

      await _open(tester, _history);

      final sheet = find.byType(EventDetailsSheet);
      expect(sheet, findsOneWidget);
      expect(
        find.descendant(of: sheet, matching: find.text('История')),
        findsOneWidget,
      );
      expect(
        find.descendant(
          of: sheet,
          matching: find.text('среда, 16 декабря 2026, 09:00 – 10:30'),
        ),
        findsOneWidget,
      );
      expect(find.text('Описание'), findsNothing);
      expect(find.byKey(EventDetailsSheet.editButton), findsNothing);
      expect(find.byKey(EventDetailsSheet.deleteButton), findsNothing);
    });

    testWidgets('should_show_a_deadline_as_a_moment', (tester) async {
      await pumpCalendar(tester, _busyDecember());

      await _open(tester, _report);

      expect(
        find.descendant(
          of: find.byType(EventDetailsSheet),
          matching: find.text('пятница, 18 декабря 2026, 23:59'),
        ),
        findsOneWidget,
      );
      expect(find.byKey(EventDetailsSheet.editButton), findsNothing);
    });

    testWidgets('should_show_the_whole_description_of_an_event', (
      tester,
    ) async {
      final longText = List.generate(
        30,
        (i) => 'Строка описания номер $i.',
      ).join(' ');
      final api = FakeCalendarApi(
        rows: [
          eventOf(
            70,
            title: 'Длинное событие',
            description: longText,
            startsAt: DateTime(2026, 12, 16, 12),
          ),
        ],
      );
      await pumpCalendar(tester, api);

      await _open(tester, api.stored.single);

      expect(find.text('Описание'), findsOneWidget);
      expect(
        tester.widget<Text>(find.byKey(EventDetailsSheet.descriptionText)).data,
        longText,
      );
    });

    testWidgets('should_say_when_an_event_has_no_description', (tester) async {
      final api = FakeCalendarApi(
        rows: [
          eventOf(
            71,
            title: 'Без описания',
            startsAt: DateTime(2026, 12, 16, 12),
          ),
        ],
      );
      await pumpCalendar(tester, api);

      await _open(tester, api.stored.single);

      expect(find.text('Описание не добавлено'), findsOneWidget);
    });

    testWidgets('should_let_the_student_change_their_own_event', (
      tester,
    ) async {
      await pumpCalendar(tester, _busyDecember());

      await _open(tester, _meeting);

      expect(find.byKey(EventDetailsSheet.editButton), findsOneWidget);
      expect(find.byKey(EventDetailsSheet.deleteButton), findsOneWidget);
    });

    testWidgets(
      'should_not_offer_changes_to_events_of_the_college_or_a_group',
      (tester) async {
        await pumpCalendar(tester, _busyDecember());

        await _open(tester, _collegeDay);

        expect(find.byType(EventDetailsSheet), findsOneWidget);
        expect(find.byKey(EventDetailsSheet.editButton), findsNothing);
        expect(find.byKey(EventDetailsSheet.deleteButton), findsNothing);

        await tester.tapAt(const Offset(10, 60)); // the scrim closes the sheet
        await transition(tester);
        await _open(tester, _groupMeeting);

        expect(find.byType(EventDetailsSheet), findsOneWidget);
        expect(find.byKey(EventDetailsSheet.editButton), findsNothing);
        expect(find.byKey(EventDetailsSheet.deleteButton), findsNothing);
      },
    );
  });

  group('a phone of 360 px', () {
    testWidgets('should_fit_long_titles_words_and_descriptions', (
      tester,
    ) async {
      final api = FakeCalendarApi(
        rows: [
          lessonOf(
            80,
            title:
                'Информационные технологии в профессиональной деятельности и '
                'автоматизация документооборота предприятия',
            type: 'LAB_WORK',
            startsAt: DateTime(2026, 12, 16, 9),
          ),
          eventOf(
            81,
            title: 'Сверхдлинноеназваниебезпробеловкоторомунекудаперенестись',
            scope: 'COLLEGE',
            description:
                'Описаниебезпробелов' * 8 +
                ' и ещё довольно длинный текст ' * 6,
            startsAt: DateTime(2026, 12, 16, 12),
            endsAt: DateTime(2026, 12, 18, 14),
          ),
          deadlineOf(
            82,
            title: 'Подготовить презентацию по результатам практики и отчёт',
            at: DateTime(2026, 12, 16, 23, 59),
          ),
        ],
      );
      await pumpCalendar(tester, api);

      expect(tester.takeException(), isNull);
      for (final row in api.stored) {
        await _open(tester, row);
        expect(tester.takeException(), isNull);
        await tester.tapAt(const Offset(10, 60));
        await transition(tester);
      }
    });
  });
}
