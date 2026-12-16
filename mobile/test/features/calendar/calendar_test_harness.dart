import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/calendar/application/calendar_providers.dart';
import 'package:flow_mobile/features/calendar/data/calendar_api.dart';
import 'package:flow_mobile/features/calendar/presentation/calendar_screen.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_calendar_api.dart';

/// Russian dates (`16 декабря`) as in the running app: main.dart does the
/// same.
void useRussianLocale() {
  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);
}

/// Puts [home] on a phone of 360×740 logical px (any overflow fails the
/// test), with [api] instead of the network and the clock at [now]. Returns
/// the container to look at providers.
Future<ProviderContainer> pumpCalendar(
  WidgetTester tester,
  FakeCalendarApi api, {
  DateTime? now,
  Widget home = const CalendarScreen(),
}) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  final container = containerFor(api, now: now);
  await tester.pumpWidget(
    UncontrolledProviderScope(
      container: container,
      child: MaterialApp(
        theme: AppTheme.light(useGoogleFonts: false),
        home: home,
      ),
    ),
  );
  await settle(tester);
  return container;
}

/// A container with [api] instead of the network and the clock at [now].
ProviderContainer containerFor(FakeCalendarApi api, {DateTime? now}) {
  final clock = now ?? testNow;
  return ProviderContainer.test(
    overrides: [
      calendarApiProvider.overrideWithValue(api),
      calendarClockProvider.overrideWithValue(() => clock),
    ],
  );
}

/// Lets a started call finish: the future, the state change after it and
/// the frame that shows the result.
Future<void> settle(WidgetTester tester) async {
  await tester.pump();
  await tester.pump();
  await tester.pump();
}

/// Waits for a page transition or a dialog / sheet (open or close): the route
/// animation of Android takes up to 800 ms.
Future<void> transition(WidgetTester tester) async {
  await tester.pump();
  await tester.pump(const Duration(seconds: 1));
  await tester.pump();
}
