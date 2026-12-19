import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/tasks/data/models/task_details.dart';
import 'package:flow_mobile/features/tasks/data/models/task_kind.dart';
import 'package:flow_mobile/features/tasks/data/models/task_person.dart';
import 'package:flow_mobile/features/tasks/presentation/task_details_screen.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/advance_button.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/submission_view.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/submit_work_sheet.dart';
import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_tasks_api.dart';
import '../tasks_test_harness.dart';

const TaskPerson _timur = TaskPerson(id: 4, fullName: 'Тимур Асанов');
const TaskPerson _aipery = TaskPerson(id: 5, fullName: 'Айпери Токтогулова');
const TaskPerson _nurlan = TaskPerson(id: 6, fullName: 'Нурлан Исаев');

/// A task set by the teacher for three students in three different states.
TaskDetails _teacherTask({double? maxScore = 100}) => TaskDetails(
  taskId: 5,
  kind: TaskKind.teacher,
  title: 'SQL-запросы',
  description: 'Решить пять задач',
  subjectName: 'Базы данных',
  deadline: DateTime(2099, 12, 21, 9, 30),
  requiresReview: true,
  maxScore: maxScore,
  author: teacherAidar,
  assignments: const [
    TaskAssignment(student: _timur, status: TaskStatus.done),
    TaskAssignment(
      student: _aipery,
      status: TaskStatus.submitted,
      submissionLink:
          'https://github.com/aipery/sql-queries-with-window-functions',
      submissionComment: 'Пятый запрос не успела',
    ),
    TaskAssignment(student: _nurlan, status: TaskStatus.inProgress),
  ],
);

void main() {
  useRussianLocale();

  group('student', () {
    testWidgets('should_show_the_task_and_my_status_when_a_student_opens_it', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1, maxScore: 100)]);

      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      expect(find.textContaining('Задача 1 с довольно'), findsOneWidget);
      expect(find.text('Описание задачи 1'), findsOneWidget);
      expect(find.text('От преподавателя'), findsOneWidget);
      expect(find.text('Базы данных'), findsOneWidget);
      expect(find.text('Срок: 20 декабря, 18:00'), findsOneWidget);
      expect(find.text('Автор: Айдар Асакеев'), findsOneWidget);
      expect(find.text('Максимальный балл: 100'), findsOneWidget);
      expect(find.text('Мой статус'), findsOneWidget);
      expect(find.text('Не начато'), findsOneWidget);
      expect(find.text('Взять в работу'), findsOneWidget);
    });

    testWidgets('should_not_name_an_author_when_the_task_is_personal', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1, kind: TaskKind.personal)]);

      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      expect(find.text('Индивидуальная задача'), findsOneWidget);
      expect(find.textContaining('Автор:'), findsNothing);
    });

    testWidgets('should_say_so_when_the_task_has_no_description', (
      tester,
    ) async {
      final task = studentTask(1);
      final api = FakeTasksApi(
        mine: [task],
        detailsById: {
          1: TaskDetails(
            taskId: 1,
            kind: TaskKind.teacher,
            title: task.title,
            requiresReview: true,
            assignments: const [
              TaskAssignment(student: _timur, status: TaskStatus.todo),
            ],
          ),
        },
      );

      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      expect(find.text('Описания нет'), findsOneWidget);
    });

    testWidgets('should_move_the_task_forward_step_by_step', (tester) async {
      final api = FakeTasksApi(mine: [studentTask(1)]);
      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await settle(tester);

      expect(find.text('Задача взята в работу'), findsOneWidget);
      expect(find.text('В процессе'), findsOneWidget);
      expect(find.text('Сдать на проверку'), findsOneWidget);

      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await waitForSheet(tester);
      await tester.tap(find.byKey(SubmitWorkSheet.submitButton));
      await waitForSheet(tester);

      expect(api.advanceCalls, [1, 1]);
      expect(find.text('Задача сдана на проверку'), findsOneWidget);
      expect(find.text('На проверке'), findsOneWidget);
      expect(find.byKey(AdvanceButton.keyOf(1)), findsNothing);
    });

    testWidgets('should_finish_a_personal_task_when_the_button_is_tapped', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [
          studentTask(
            1,
            kind: TaskKind.personal,
            status: TaskStatus.inProgress,
          ),
        ],
      );
      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      await tester.tap(find.text('Завершить'));
      await settle(tester);

      expect(find.text('Задача завершена'), findsOneWidget);
      expect(find.text('Готово'), findsOneWidget);
      expect(find.byKey(AdvanceButton.keyOf(1)), findsNothing);
    });

    testWidgets('should_show_the_own_score_when_the_work_is_graded', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [
          studentTask(1, status: TaskStatus.done, score: 87.5, maxScore: 100),
        ],
      );

      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      expect(find.text('Оценка: 87,5/100'), findsOneWidget);
      expect(find.text('Готово'), findsOneWidget);
      expect(find.byKey(AdvanceButton.keyOf(1)), findsNothing);
    });

    testWidgets('should_list_the_team_when_the_task_is_a_group_task', (
      tester,
    ) async {
      final task = studentTask(1, kind: TaskKind.group);
      final api = FakeTasksApi(
        mine: [task],
        detailsById: {
          1: TaskDetails(
            taskId: 1,
            kind: TaskKind.group,
            title: task.title,
            requiresReview: true,
            assignments: const [
              TaskAssignment(student: _timur, status: TaskStatus.inProgress),
              TaskAssignment(student: _aipery, status: TaskStatus.todo),
              TaskAssignment(student: _nurlan, status: TaskStatus.done),
            ],
          ),
        },
      );

      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      expect(find.text('Команда'), findsOneWidget);
      expect(find.text('Тимур Асанов'), findsOneWidget);
      expect(find.text('Айпери Токтогулова'), findsOneWidget);
      expect(find.text('Нурлан Исаев'), findsOneWidget);
    });

    testWidgets('should_show_snackbar_and_keep_the_status_when_advance_fails', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)])
        ..advanceError = const ApiException(message: 'Задача уже изменена');
      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await settle(tester);

      expect(find.text('Задача уже изменена'), findsOneWidget);
      expect(find.text('Не начато'), findsOneWidget);
      expect(find.byKey(AdvanceButton.keyOf(1)), findsOneWidget);
    });

    testWidgets('should_show_skeleton_when_the_task_is_loading', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)]);
      api.detailsGate = Completer<void>();

      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      expect(find.byType(Skeleton), findsWidgets);
    });

    testWidgets('should_show_error_and_retry_when_the_task_does_not_load', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)])
        ..detailsError = const ApiException(
          message: 'Задача не найдена',
          statusCode: 404,
        );
      await pumpTasks(tester, api, home: const TaskDetailsScreen(taskId: 1));

      expect(find.text('Задача не найдена'), findsOneWidget);

      api.detailsError = null;
      await tester.tap(find.text('Повторить'));
      await settle(tester);

      expect(find.text('Описание задачи 1'), findsOneWidget);
    });
  });

  group('teacher', () {
    FakeTasksApi apiWithTask({double? maxScore = 100}) =>
        FakeTasksApi(detailsById: {5: _teacherTask(maxScore: maxScore)});

    Future<void> openTask(WidgetTester tester, FakeTasksApi api) => pumpTasks(
      tester,
      api,
      home: const TaskDetailsScreen(taskId: 5),
      role: UserRole.teacher,
    );

    testWidgets('should_show_every_work_with_the_fitting_actions', (
      tester,
    ) async {
      await openTask(tester, apiWithTask());

      expect(find.text('Работы студентов'), findsOneWidget);
      expect(find.text('Тимур Асанов'), findsOneWidget);
      expect(find.text('Айпери Токтогулова'), findsOneWidget);
      expect(find.text('Нурлан Исаев'), findsOneWidget);
      // Handed in: accept or send back.
      expect(find.byKey(AssignmentTile.acceptKey(5)), findsOneWidget);
      expect(find.byKey(AssignmentTile.sendBackKey(5)), findsOneWidget);
      // Accepted: the score.
      expect(find.byKey(AssignmentTile.scoreFieldKey(4)), findsOneWidget);
      expect(find.byKey(AssignmentTile.saveScoreKey(4)), findsOneWidget);
      // Still working: nothing to do.
      expect(find.byKey(AssignmentTile.acceptKey(6)), findsNothing);
      expect(find.byKey(AssignmentTile.scoreFieldKey(6)), findsNothing);
      // The student's own part is not shown to the teacher.
      expect(find.text('Мой статус'), findsNothing);
      expect(find.text('Взять в работу'), findsNothing);
    });

    testWidgets('should_show_the_handed_in_link_and_copy_it', (tester) async {
      final copied = <String>[];
      tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
        SystemChannels.platform,
        (call) async {
          if (call.method == 'Clipboard.setData') {
            copied.add((call.arguments as Map)['text'] as String);
          }
          return null;
        },
      );
      addTearDown(
        () => tester.binding.defaultBinaryMessenger.setMockMethodCallHandler(
          SystemChannels.platform,
          null,
        ),
      );
      await openTask(tester, apiWithTask());

      expect(
        find.text(
          'https://github.com/aipery/sql-queries-with-window-functions',
        ),
        findsOneWidget,
      );
      expect(find.text('«Пятый запрос не успела»'), findsOneWidget);
      expect(find.byType(SubmissionView), findsOneWidget);

      await tester.tap(find.byKey(SubmissionView.copyLinkButton));
      await settle(tester);

      expect(copied, [
        'https://github.com/aipery/sql-queries-with-window-functions',
      ]);
      expect(find.text('Ссылка скопирована'), findsOneWidget);
    });

    testWidgets('should_accept_the_work_and_confirm_it_with_a_snackbar', (
      tester,
    ) async {
      final api = apiWithTask();
      await openTask(tester, api);

      await tester.tap(find.byKey(AssignmentTile.acceptKey(5)));
      await settle(tester);

      expect(api.acceptCalls.single, (taskId: 5, studentId: 5));
      expect(find.text('Работа принята'), findsOneWidget);
      // Accepted work can be graded now; the accept buttons are gone.
      expect(find.byKey(AssignmentTile.scoreFieldKey(5)), findsOneWidget);
      expect(find.byKey(AssignmentTile.acceptKey(5)), findsNothing);
    });

    testWidgets('should_send_the_work_back_and_confirm_it_with_a_snackbar', (
      tester,
    ) async {
      final api = apiWithTask();
      await openTask(tester, api);

      await tester.tap(find.byKey(AssignmentTile.sendBackKey(5)));
      await settle(tester);

      expect(api.sendBackCalls.single, (taskId: 5, studentId: 5));
      expect(find.text('Работа возвращена на доработку'), findsOneWidget);
      expect(find.byKey(AssignmentTile.acceptKey(5)), findsNothing);
      expect(find.byKey(AssignmentTile.scoreFieldKey(5)), findsNothing);
    });

    testWidgets('should_save_the_score_and_confirm_it_with_a_snackbar', (
      tester,
    ) async {
      final api = apiWithTask();
      await openTask(tester, api);

      await tester.enterText(
        find.byKey(AssignmentTile.scoreFieldKey(4)),
        '87,5',
      );
      await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
      await settle(tester);

      expect(api.scoreCalls.single, (taskId: 5, studentId: 4, score: 87.5));
      expect(find.text('Оценка сохранена'), findsOneWidget);
      // The field shows what the backend has stored.
      expect(find.widgetWithText(TextField, '87,5'), findsOneWidget);
    });

    testWidgets('should_accept_a_score_typed_with_a_dot', (tester) async {
      final api = apiWithTask();
      await openTask(tester, api);

      await tester.enterText(
        find.byKey(AssignmentTile.scoreFieldKey(4)),
        '92.25',
      );
      await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
      await settle(tester);

      expect(api.scoreCalls.single.score, 92.25);
    });

    testWidgets('should_save_the_score_when_done_is_pressed_on_the_keyboard', (
      tester,
    ) async {
      final api = apiWithTask();
      await openTask(tester, api);

      await tester.enterText(find.byKey(AssignmentTile.scoreFieldKey(4)), '70');
      await tester.testTextInput.receiveAction(TextInputAction.done);
      await settle(tester);

      expect(api.scoreCalls.single.score, 70);
      expect(find.text('Оценка сохранена'), findsOneWidget);
    });

    testWidgets('should_ask_for_a_number_when_the_score_is_not_a_number', (
      tester,
    ) async {
      final api = apiWithTask();
      await openTask(tester, api);

      await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
      await tester.pump();
      expect(find.text('Введите число'), findsOneWidget);

      await tester.enterText(
        find.byKey(AssignmentTile.scoreFieldKey(4)),
        'abc',
      );
      await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
      await tester.pump();

      expect(find.text('Введите число'), findsOneWidget);
      expect(api.scoreCalls, isEmpty);
    });

    testWidgets('should_refuse_a_score_outside_the_range_of_the_task', (
      tester,
    ) async {
      final api = apiWithTask();
      await openTask(tester, api);

      await tester.enterText(
        find.byKey(AssignmentTile.scoreFieldKey(4)),
        '150',
      );
      await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
      await tester.pump();
      expect(find.text('От 0 до 100'), findsOneWidget);

      await tester.enterText(find.byKey(AssignmentTile.scoreFieldKey(4)), '-1');
      await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
      await tester.pump();
      expect(find.text('От 0 до 100'), findsOneWidget);
      expect(api.scoreCalls, isEmpty);

      // The error goes away with the first valid score.
      await tester.enterText(
        find.byKey(AssignmentTile.scoreFieldKey(4)),
        '100',
      );
      await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
      await settle(tester);
      expect(find.text('От 0 до 100'), findsNothing);
      expect(api.scoreCalls.single.score, 100);
    });

    testWidgets(
      'should_allow_any_non_negative_score_when_the_task_has_no_maximum',
      (tester) async {
        final api = apiWithTask(maxScore: null);
        await openTask(tester, api);

        await tester.enterText(
          find.byKey(AssignmentTile.scoreFieldKey(4)),
          '-3',
        );
        await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
        await tester.pump();
        expect(find.text('Оценка не может быть отрицательной'), findsOneWidget);

        await tester.enterText(
          find.byKey(AssignmentTile.scoreFieldKey(4)),
          '250',
        );
        await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
        await settle(tester);

        expect(api.scoreCalls.single.score, 250);
      },
    );

    testWidgets('should_show_snackbar_and_keep_the_text_when_saving_fails', (
      tester,
    ) async {
      final api = apiWithTask()
        ..scoreError = const ApiException(message: 'Оценка выше максимальной');
      await openTask(tester, api);

      await tester.enterText(find.byKey(AssignmentTile.scoreFieldKey(4)), '99');
      await tester.tap(find.byKey(AssignmentTile.saveScoreKey(4)));
      await settle(tester);

      expect(find.text('Оценка выше максимальной'), findsOneWidget);
      expect(find.text('Оценка сохранена'), findsNothing);
      expect(find.widgetWithText(TextField, '99'), findsOneWidget);
    });

    testWidgets('should_show_snackbar_and_keep_the_buttons_when_accept_fails', (
      tester,
    ) async {
      final api = apiWithTask()
        ..acceptError = const ApiException(message: 'Работа уже проверена');
      await openTask(tester, api);

      await tester.tap(find.byKey(AssignmentTile.acceptKey(5)));
      await settle(tester);

      expect(find.text('Работа уже проверена'), findsOneWidget);
      expect(find.text('Работа принята'), findsNothing);
      expect(find.byKey(AssignmentTile.acceptKey(5)), findsOneWidget);
    });

    testWidgets('should_say_so_when_the_task_is_assigned_to_nobody', (
      tester,
    ) async {
      final task = _teacherTask();
      final api = FakeTasksApi(
        detailsById: {
          5: TaskDetails(
            taskId: 5,
            kind: TaskKind.teacher,
            title: task.title,
            requiresReview: true,
          ),
        },
      );

      await openTask(tester, api);

      expect(find.text('Никому не назначено'), findsOneWidget);
    });
  });
}
