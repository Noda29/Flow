import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/feed/data/feed_api.dart';
import 'package:flow_mobile/features/feed/presentation/feed_screen.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_feed_api.dart';

/// Russian dates (`15 дек.`) as in the running app: main.dart does the same.
void useRussianLocale() {
  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);
}

/// Puts [home] on a phone of 360×740 logical px (any overflow fails the
/// test), signed in as the fake backend's student, with [api] instead of the
/// network. Returns the container to look at providers.
Future<ProviderContainer> pumpFeed(
  WidgetTester tester,
  FakeFeedApi api, {
  Widget home = const FeedScreen(),
}) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  final container = ProviderContainer.test(
    overrides: [
      feedApiProvider.overrideWithValue(api),
      authProvider.overrideWith(() => FakeAuth(studentUser())),
    ],
  );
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
