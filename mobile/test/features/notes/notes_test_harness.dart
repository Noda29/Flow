import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/notes/data/notes_api.dart';
import 'package:flow_mobile/features/notes/presentation/notes_screen.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_notes_api.dart';

/// Russian dates (`15 декабря`) as in the running app: main.dart does the same.
void useRussianLocale() {
  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);
}

/// Puts [home] on a phone of 360×740 logical px (any overflow fails the
/// test), with [api] instead of the network. Returns the container to look at
/// providers.
Future<ProviderContainer> pumpNotes(
  WidgetTester tester,
  FakeNotesApi api, {
  Widget home = const NotesScreen(),
}) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  final container = ProviderContainer.test(
    overrides: [notesApiProvider.overrideWithValue(api)],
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

/// Lets a started call finish: the future, the reload after it and the frame
/// that shows its SnackBar.
Future<void> settle(WidgetTester tester) async {
  await tester.pump();
  await tester.pump();
  await tester.pump();
}

/// Waits for a page transition (open or close a route, a dialog): the route
/// animation of Android takes up to 800 ms.
Future<void> transition(WidgetTester tester) async {
  await tester.pump();
  await tester.pump(const Duration(seconds: 1));
  await tester.pump();
}
