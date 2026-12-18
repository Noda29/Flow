import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/community/data/community_api.dart';
import 'package:flow_mobile/features/community/presentation/community_screen.dart';
import 'package:flutter/foundation.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_community_api.dart';

/// Russian dates (`15 дек.`) as in the running app: main.dart does the same.
void useRussianLocale() {
  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);
}

/// [child] as a tab of the app shows it: while [shown] is false the tab is
/// hidden and its tickers are off, the way the tab shell hides a tab.
class HiddenWhen extends StatelessWidget {
  const HiddenWhen(this.shown, {super.key, required this.child});

  final ValueListenable<bool> shown;
  final Widget child;

  @override
  Widget build(BuildContext context) => ValueListenableBuilder<bool>(
    valueListenable: shown,
    builder: (context, visible, child) => Offstage(
      offstage: !visible,
      child: TickerMode(enabled: visible, child: child!),
    ),
    child: child,
  );
}

/// Puts [home] on a phone of 360×740 logical px (any overflow fails the
/// test), signed in as the fake backend's student, with [api] instead of the
/// network. Returns the container to look at providers.
Future<ProviderContainer> pumpCommunity(
  WidgetTester tester,
  FakeCommunityApi api, {
  Widget home = const CommunityScreen(),
}) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  final container = ProviderContainer.test(
    overrides: [
      communityApiProvider.overrideWithValue(api),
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
  await tester.pump();
  await tester.pump();
  return container;
}

/// Lets a started call finish: the future, the state change after it and
/// the frame that shows the result.
Future<void> settle(WidgetTester tester) async {
  await tester.pump();
  await tester.pump();
  await tester.pump();
}

/// Waits for a page transition (open or close a route): the route animation
/// of Android takes up to 800 ms.
Future<void> transition(WidgetTester tester) async {
  await tester.pump();
  await tester.pump(const Duration(seconds: 1));
  await tester.pump();
}
