import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/router/app_routes.dart';
import 'package:flow_mobile/core/router/app_shell.dart';
import 'package:flow_mobile/core/theme/app_theme.dart';
import 'package:flow_mobile/features/tasks/data/models/authored_task.dart';
import 'package:flow_mobile/features/tasks/data/models/task_kind.dart';
import 'package:flow_mobile/features/tasks/data/tasks_api.dart';
import 'package:flow_mobile/features/tasks/presentation/my_tasks_view.dart';
import 'package:flow_mobile/features/tasks/presentation/task_details_screen.dart';
import 'package:flow_mobile/features/tasks/presentation/tasks_screen.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/create_task_sheet.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:go_router/go_router.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_tasks_api.dart';
import '../tasks_test_harness.dart';

// Why this file exists. In the running app the Tasks tab sits in a
// ShellRoute whose tab pages have no key, so a tab switch only updates that
// page in place and whatever was pushed on the shell's navigator stays on top
// of the NEW tab: a task card or the «Новая задача» form would hang over
// «Прогресс». The screens therefore open on the root navigator, above the tab
// bar, where no tab can be tapped while they are open. The widget tests of
// the other files have no shell, so these run the tab inside the real
// AppShell, with tab pages built the way app_router.dart builds them.

/// The Tasks tab (and a stub second tab) inside the real [AppShell].
Future<void> _pumpInShell(
  WidgetTester tester,
  FakeTasksApi api, {
  UserRole role = UserRole.student,
}) async {
  tester.view.devicePixelRatio = 2;
  tester.view.physicalSize = const Size(720, 1480);
  addTearDown(tester.view.reset);
  final userId = role == UserRole.student ? api.studentId : teacherAidar.id;
  final router = GoRouter(
    initialLocation: AppRoutes.tasks,
    routes: [
      ShellRoute(
        builder: (context, state, child) =>
            AppShell(location: state.matchedLocation, child: child),
        routes: [
          GoRoute(
            path: AppRoutes.tasks,
            pageBuilder: (context, state) =>
                const NoTransitionPage<void>(child: TasksScreen()),
          ),
          GoRoute(
            path: AppRoutes.progress,
            pageBuilder: (context, state) => const NoTransitionPage<void>(
              child: Center(child: Text('Экран прогресса')),
            ),
          ),
        ],
      ),
    ],
  );
  addTearDown(router.dispose);
  final container = ProviderContainer.test(
    overrides: [
      tasksApiProvider.overrideWithValue(api),
      authProvider.overrideWith(() => FakeAuth(userWithRole(role, id: userId))),
    ],
  );
  await tester.pumpWidget(
    UncontrolledProviderScope(
      container: container,
      child: MaterialApp.router(
        theme: AppTheme.light(useGoogleFonts: false),
        routerConfig: router,
      ),
    ),
  );
  await tester.pump();
  await tester.pump();
}

/// A route or a sheet slides in or out (the way back is the slower one).
Future<void> _slide(WidgetTester tester) async {
  await tester.pump();
  await tester.pump(const Duration(seconds: 1));
  await tester.pump();
}

/// The tab bar, if a finger could still reach it.
Finder _reachableTabBar() => find.byType(NavigationBar).hitTestable();

void main() {
  useRussianLocale();

  testWidgets('should_open_a_task_card_above_the_tab_bar_for_a_student', (
    tester,
  ) async {
    final api = FakeTasksApi(mine: [studentTask(7)]);
    await _pumpInShell(tester, api);
    expect(_reachableTabBar(), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('task.7')));
    await _slide(tester);

    expect(find.byType(TaskDetailsScreen), findsOneWidget);
    expect(_reachableTabBar(), findsNothing);
  });

  testWidgets('should_show_the_list_and_the_tab_bar_again_after_back', (
    tester,
  ) async {
    final api = FakeTasksApi(mine: [studentTask(7)]);
    await _pumpInShell(tester, api);
    await tester.tap(find.byKey(const ValueKey('task.7')));
    await _slide(tester);

    await tester.pageBack();
    await _slide(tester);

    expect(find.byType(TaskDetailsScreen), findsNothing);
    expect(find.byType(MyTasksView), findsOneWidget);
    expect(_reachableTabBar(), findsOneWidget);
  });

  testWidgets('should_open_a_task_card_above_the_tab_bar_for_a_teacher', (
    tester,
  ) async {
    final api = FakeTasksApi(
      authored: [
        AuthoredTask(
          taskId: 5,
          kind: TaskKind.teacher,
          title: 'Задача группе 5',
          subjectName: 'Базы данных',
          deadline: DateTime(2099, 12, 21),
          assigned: 4,
          submitted: 2,
          done: 1,
        ),
      ],
    );
    await _pumpInShell(tester, api, role: UserRole.teacher);
    expect(_reachableTabBar(), findsOneWidget);

    await tester.tap(find.byKey(const ValueKey('authored.5')));
    await _slide(tester);

    expect(find.byType(TaskDetailsScreen), findsOneWidget);
    expect(_reachableTabBar(), findsNothing);
  });

  testWidgets('should_open_the_new_task_form_above_the_tab_bar', (
    tester,
  ) async {
    final api = FakeTasksApi();
    await _pumpInShell(tester, api);
    expect(_reachableTabBar(), findsOneWidget);

    await tester.tap(find.byKey(MyTasksView.createButton));
    await _slide(tester);

    expect(find.byType(CreateTaskSheet), findsOneWidget);
    expect(_reachableTabBar(), findsNothing);
  });

  testWidgets('should_show_the_tab_bar_again_when_the_form_is_cancelled', (
    tester,
  ) async {
    final api = FakeTasksApi();
    await _pumpInShell(tester, api);
    await tester.tap(find.byKey(MyTasksView.createButton));
    await _slide(tester);

    await tester.tap(find.text('Отмена'));
    await _slide(tester);

    expect(find.byType(CreateTaskSheet), findsNothing);
    expect(_reachableTabBar(), findsOneWidget);
  });
}
