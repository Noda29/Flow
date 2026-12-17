import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/tasks/data/models/authored_task.dart';
import 'package:flow_mobile/features/tasks/data/models/task_details.dart';
import 'package:flow_mobile/features/tasks/data/models/task_kind.dart';
import 'package:flow_mobile/features/tasks/data/models/task_person.dart';
import 'package:flow_mobile/features/tasks/presentation/authored_tasks_view.dart';
import 'package:flow_mobile/features/tasks/presentation/task_details_screen.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/load_more_footer.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/task_tile.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_tasks_api.dart';
import '../tasks_test_harness.dart';

AuthoredTask _authored(
  int id, {
  int assigned = 4,
  int submitted = 2,
  int done = 1,
  TaskKind kind = TaskKind.teacher,
}) => AuthoredTask(
  taskId: id,
  kind: kind,
  title: 'Задача группе $id с довольно длинным названием для узкого экрана',
  subjectName: 'Базы данных',
  deadline: DateTime(2099, 12, 21),
  assigned: assigned,
  submitted: submitted,
  done: done,
);

void main() {
  useRussianLocale();

  Future<void> pumpTeacher(WidgetTester tester, FakeTasksApi api) => pumpTasks(
    tester,
    api,
    home: const AuthoredTasksView(),
    role: UserRole.teacher,
  );

  final taskList = find.descendant(
    of: find.byType(RefreshIndicator),
    matching: find.byType(Scrollable),
  );

  testWidgets('should_show_skeleton_when_tasks_are_loading', (tester) async {
    final api = FakeTasksApi(authored: [_authored(1)]);
    // The list has no gate of its own: hold it with a never-ending error-free
    // future by pausing the fake on the first call.
    api.authoredGate = Completer<void>();

    await pumpTeacher(tester, api);

    expect(find.byType(Skeleton), findsWidgets);
  });

  testWidgets('should_show_empty_state_when_the_teacher_has_no_tasks', (
    tester,
  ) async {
    await pumpTeacher(tester, FakeTasksApi());

    expect(find.text('Вы ещё не создавали задач'), findsOneWidget);
  });

  testWidgets('should_show_error_and_retry_when_tasks_fail_to_load', (
    tester,
  ) async {
    final api = FakeTasksApi(authored: [_authored(1)])
      ..authoredError = const ApiException(message: 'Сервер не отвечает');
    await pumpTeacher(tester, api);

    expect(find.text('Сервер не отвечает'), findsOneWidget);

    api.authoredError = null;
    await tester.tap(find.text('Повторить'));
    await settle(tester);

    expect(find.byType(AuthoredTaskTile), findsOneWidget);
  });

  testWidgets('should_show_how_many_works_wait_and_how_many_are_done', (
    tester,
  ) async {
    final api = FakeTasksApi(
      authored: [
        _authored(1, assigned: 4, submitted: 2, done: 1),
        _authored(2, assigned: 30, submitted: 0, done: 30),
      ],
    );

    await pumpTeacher(tester, api);

    expect(find.byType(AuthoredTaskTile), findsNWidgets(2));
    expect(find.text('На проверке: 2'), findsOneWidget);
    expect(find.text('Готово: 1 из 4'), findsOneWidget);
    expect(find.text('На проверке: 0'), findsOneWidget);
    expect(find.text('Готово: 30 из 30'), findsOneWidget);
    expect(find.text('Срок: 21 декабря'), findsNWidgets(2));
    expect(find.text('Базы данных · От преподавателя'), findsNWidgets(2));
  });

  testWidgets('should_not_show_more_done_than_assigned_when_counts_disagree', (
    tester,
  ) async {
    final api = FakeTasksApi(authored: [_authored(1, assigned: 5, done: 17)]);

    await pumpTeacher(tester, api);

    expect(find.text('Готово: 5 из 5'), findsOneWidget);
  });

  testWidgets('should_open_the_works_when_a_task_is_tapped', (tester) async {
    final api = FakeTasksApi(
      authored: [_authored(5)],
      detailsById: {
        5: const TaskDetails(
          taskId: 5,
          kind: TaskKind.teacher,
          title: 'SQL-запросы',
          description: 'Решить пять задач',
          requiresReview: true,
          maxScore: 100,
          author: teacherAidar,
          assignments: [
            TaskAssignment(
              student: TaskPerson(id: 5, fullName: 'Айпери Токтогулова'),
              status: TaskStatus.submitted,
            ),
          ],
        ),
      },
    );
    await pumpTeacher(tester, api);

    await tester.tap(find.byKey(const ValueKey('authored.5')));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 400));
    await tester.pump();

    expect(find.byType(TaskDetailsScreen), findsOneWidget);
    expect(find.text('Айпери Токтогулова'), findsOneWidget);
    expect(find.byKey(AssignmentTile.acceptKey(5)), findsOneWidget);
  });

  testWidgets('should_tell_a_screen_reader_that_a_card_is_a_button', (
    tester,
  ) async {
    final semantics = tester.ensureSemantics();
    await pumpTeacher(tester, FakeTasksApi(authored: [_authored(5)]));

    expect(
      tester.getSemantics(find.byKey(const ValueKey('authored.5'))),
      isSemantics(isButton: true, hasTapAction: true),
    );
    semantics.dispose();
  });

  testWidgets('should_load_the_next_page_when_show_more_is_tapped', (
    tester,
  ) async {
    final api = FakeTasksApi(
      authored: [for (var id = 1; id <= 25; id++) _authored(id)],
    );
    await pumpTeacher(tester, api);
    await tester.scrollUntilVisible(
      find.byKey(LoadMoreFooter.buttonKey),
      400,
      scrollable: taskList,
    );

    await tester.tap(find.byKey(LoadMoreFooter.buttonKey));
    await settle(tester);

    expect(api.authoredPages, [0, 1]);
    await tester.scrollUntilVisible(
      find.byKey(const ValueKey('authored.25')),
      400,
      scrollable: taskList,
    );
    expect(find.byKey(LoadMoreFooter.buttonKey), findsNothing);
  });
}
