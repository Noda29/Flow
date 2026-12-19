import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/tasks/data/tasks_api.dart';
import 'package:flow_mobile/features/tasks/presentation/tasks_screen.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:intl/date_symbol_data_local.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import 'fake_tasks_api.dart';

/// Russian dates (`20 декабря`) as in the running app: main.dart does the same.
void useRussianLocale() {
  setUpAll(() async {
    await initializeDateFormatting('ru');
    Intl.defaultLocale = 'ru';
  });
  tearDownAll(() => Intl.defaultLocale = null);
}

/// Puts [home] on a phone of 360×740 logical px (any overflow fails the
/// test), signed in as [role], with [api] instead of the network.
/// Returns the container to look at providers.
Future<ProviderContainer> pumpTasks(
  WidgetTester tester,
  FakeTasksApi api, {
  Widget home = const TasksScreen(),
  UserRole role = UserRole.student,
}) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  // The fake backend's student is signed in; a teacher is a different user.
  final userId = role == UserRole.student ? api.studentId : teacherAidar.id;
  final container = ProviderContainer.test(
    overrides: [
      tasksApiProvider.overrideWithValue(api),
      authProvider.overrideWith(() => FakeAuth(userWithRole(role, id: userId))),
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

/// Lets a started call finish: the future, the reload after it and the
/// frame that shows its SnackBar.
Future<void> settle(WidgetTester tester) async {
  await tester.pump();
  await tester.pump();
  await tester.pump();
}

/// Lets a bottom sheet finish sliding in or out (its animation is not over
/// after [settle]'s three frames).
Future<void> waitForSheet(WidgetTester tester) async {
  await tester.pump();
  await tester.pump();
  await tester.pump(const Duration(milliseconds: 500));
}
