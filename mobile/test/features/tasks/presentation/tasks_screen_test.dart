import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/features/tasks/presentation/authored_tasks_view.dart';
import 'package:flow_mobile/features/tasks/presentation/my_tasks_view.dart';
import 'package:flow_mobile/features/tasks/presentation/tasks_screen.dart';
import 'package:flutter_test/flutter_test.dart';

import '../fake_tasks_api.dart';
import '../tasks_test_harness.dart';

void main() {
  useRussianLocale();

  testWidgets('should_show_my_tasks_when_a_student_opens_the_tab', (
    tester,
  ) async {
    final api = FakeTasksApi(mine: [studentTask(1)]);

    await pumpTasks(tester, api);

    expect(find.byType(TasksScreen), findsOneWidget);
    expect(find.byType(MyTasksView), findsOneWidget);
    expect(find.text('Мои задачи'), findsWidgets);
    expect(api.authoredPages, isEmpty);
  });

  testWidgets('should_show_authored_tasks_when_a_teacher_opens_the_tab', (
    tester,
  ) async {
    final api = FakeTasksApi();

    await pumpTasks(tester, api, role: UserRole.teacher);

    expect(find.byType(AuthoredTasksView), findsOneWidget);
    expect(find.text('Задачи группам'), findsOneWidget);
    expect(api.authoredPages, [0]);
    expect(api.myCalls, isEmpty);
  });

  for (final role in [UserRole.curator, UserRole.admin, UserRole.unknown]) {
    testWidgets('should_say_there_are_no_tasks_for_role_${role.code}', (
      tester,
    ) async {
      final api = FakeTasksApi();

      await pumpTasks(tester, api, role: role);

      expect(find.text('Для вашей роли задач нет'), findsOneWidget);
      expect(api.myCalls, isEmpty);
      expect(api.authoredPages, isEmpty);
    });
  }
}
