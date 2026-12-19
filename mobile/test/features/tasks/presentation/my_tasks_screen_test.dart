import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/widgets/async_state_view.dart';
import 'package:flow_mobile/features/tasks/application/tasks_providers.dart';
import 'package:flow_mobile/features/tasks/data/models/task_kind.dart';
import 'package:flow_mobile/features/tasks/data/models/task_person.dart';
import 'package:flow_mobile/features/tasks/presentation/my_tasks_view.dart';
import 'package:flow_mobile/features/tasks/presentation/task_details_screen.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/advance_button.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/submit_work_sheet.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/create_task_sheet.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/load_more_footer.dart';
import 'package:flow_mobile/features/tasks/presentation/widgets/task_tile.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';

import '../fake_tasks_api.dart';
import '../tasks_test_harness.dart';

void main() {
  useRussianLocale();

  /// The vertical list (the filters are a horizontal one).
  final taskList = find.descendant(
    of: find.byType(RefreshIndicator),
    matching: find.byType(Scrollable),
  );

  /// The filters do not fit a 360 px phone (the test font is wide too), so
  /// the bar is scrolled sideways until the button is on screen.
  Future<void> tapFilter(WidgetTester tester, MyTasksFilter filter) async {
    final button = find.byKey(MyTasksView.filterKey(filter));
    // Scrolls until the button is built, then brings it fully on screen.
    await tester.scrollUntilVisible(
      button,
      100,
      scrollable: find.descendant(
        of: find.byKey(MyTasksView.filterBar),
        matching: find.byType(Scrollable),
      ),
    );
    await tester.ensureVisible(button);
    await tester.pump(); // the new scroll position is laid out
    await tester.tap(button);
    await settle(tester);
  }

  group('states', () {
    testWidgets('should_show_skeleton_when_tasks_are_loading', (tester) async {
      final api = FakeTasksApi(mine: [studentTask(1)])
        ..myGate = Completer<void>();

      await pumpTasks(tester, api);

      expect(find.byType(Skeleton), findsWidgets);
      expect(find.byType(TaskTile), findsNothing);
    });

    testWidgets('should_show_empty_state_when_there_are_no_tasks', (
      tester,
    ) async {
      await pumpTasks(tester, FakeTasksApi());

      expect(find.text('Задач нет'), findsOneWidget);
      expect(find.byType(TaskTile), findsNothing);
      // The filters and «Новая задача» stay: the student can still add one.
      expect(find.byKey(MyTasksView.createButton), findsOneWidget);
      expect(find.byKey(MyTasksView.filterBar), findsOneWidget);
    });

    testWidgets('should_show_error_and_retry_when_tasks_fail_to_load', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)])
        ..myError = const ApiException(message: 'Сервер не отвечает');
      await pumpTasks(tester, api);

      expect(find.text('Сервер не отвечает'), findsOneWidget);

      api.myError = null;
      await tester.tap(find.text('Повторить'));
      await settle(tester);

      expect(find.byType(TaskTile), findsOneWidget);
    });
  });

  group('list', () {
    testWidgets('should_show_status_deadline_and_people_when_list_is_loaded', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [
          studentTask(1, status: TaskStatus.inProgress),
          studentTask(
            2,
            kind: TaskKind.group,
            assignees: const [
              TaskPerson(id: 4, fullName: 'Тимур Асанов'),
              TaskPerson(id: 5, fullName: 'Айпери Токтогулова'),
            ],
          ),
          studentTask(3, kind: TaskKind.personal),
        ],
      );

      await pumpTasks(tester, api);

      expect(find.byType(TaskTile), findsNWidgets(3));
      expect(find.text('Срок: 20 декабря'), findsNWidgets(3));
      expect(find.text('В процессе'), findsOneWidget);
      expect(find.text('Не начато'), findsNWidgets(2));
      expect(find.text('Базы данных · От преподавателя'), findsOneWidget);
      expect(find.text('Базы данных · Групповая задача'), findsOneWidget);
      expect(find.text('От: Айдар Асакеев'), findsOneWidget);
      expect(
        find.text('Команда: Тимур Асанов, Айпери Токтогулова'),
        findsOneWidget,
      );
    });

    testWidgets('should_mark_only_open_work_past_its_deadline_as_overdue', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [
          studentTask(1, deadline: DateTime(2020, 1, 10, 18)),
          studentTask(
            2,
            status: TaskStatus.submitted,
            deadline: DateTime(2020, 1, 10, 18),
          ),
          studentTask(3),
        ],
      );

      await pumpTasks(tester, api);

      expect(find.byType(TaskTile), findsNWidgets(3));
      expect(find.text('Просрочено'), findsOneWidget);
      expect(
        find.descendant(
          of: find.byType(TaskTile).first,
          matching: find.text('Просрочено'),
        ),
        findsOneWidget,
      );
    });

    testWidgets('should_show_the_score_when_the_task_is_graded', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [
          studentTask(1, status: TaskStatus.done, score: 87.5, maxScore: 100),
        ],
      );

      await pumpTasks(tester, api);
      await tapFilter(tester, MyTasksFilter.finished);

      expect(find.text('87,5/100'), findsOneWidget);
    });

    testWidgets('should_fit_a_narrow_phone_when_names_are_very_long', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [
          studentTask(
            1,
            kind: TaskKind.group,
            assignees: [
              for (var i = 0; i < 6; i++)
                TaskPerson(
                  id: i,
                  fullName: 'Очень-Длинноеимя Фамилияоченьдлинная $i',
                ),
            ],
          ),
        ],
      );

      await pumpTasks(tester, api);

      expect(find.byType(TaskTile), findsOneWidget);
      expect(tester.takeException(), isNull);
    });

    testWidgets('should_open_the_task_when_a_card_is_tapped', (tester) async {
      final api = FakeTasksApi(mine: [studentTask(7)]);
      await pumpTasks(tester, api);

      await tester.tap(find.byKey(const ValueKey('task.7')));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      await tester.pump();

      expect(find.byType(TaskDetailsScreen), findsOneWidget);
      expect(api.detailsCalls, [7]);
      expect(find.text('Описание задачи 7'), findsOneWidget);
    });

    testWidgets('should_tell_a_screen_reader_that_a_card_is_a_button', (
      tester,
    ) async {
      final semantics = tester.ensureSemantics();
      await pumpTasks(tester, FakeTasksApi(mine: [studentTask(7)]));

      expect(
        tester.getSemantics(find.byKey(const ValueKey('task.7'))),
        isSemantics(isButton: true, hasTapAction: true),
      );
      semantics.dispose();
    });

    testWidgets('should_reload_the_list_when_it_is_pulled_down', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)]);
      await pumpTasks(tester, api);
      expect(api.myCalls, hasLength(1));

      api.mine = [studentTask(1), studentTask(2)];
      await tester.fling(taskList, const Offset(0, 400), 1000);
      await tester.pump();
      await tester.pump(const Duration(seconds: 1));
      await tester.pump(const Duration(seconds: 1));

      expect(api.myCalls, hasLength(2));
      expect(find.byType(TaskTile), findsNWidgets(2));
    });
  });

  group('filters', () {
    testWidgets('should_ask_the_backend_for_open_tasks_of_any_kind_at_start', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)]);

      await pumpTasks(tester, api);

      expect(api.myCalls.single, (kind: null, done: false, page: 0, size: 20));
    });

    testWidgets('should_ask_for_the_kind_when_a_kind_filter_is_tapped', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [
          studentTask(1, kind: TaskKind.personal),
          studentTask(2, kind: TaskKind.teacher),
          studentTask(3, kind: TaskKind.group),
        ],
      );
      await pumpTasks(tester, api);

      await tapFilter(tester, MyTasksFilter.personal);
      expect(api.myCalls.last, (
        kind: 'PERSONAL',
        done: false,
        page: 0,
        size: 20,
      ));
      expect(find.byType(TaskTile), findsOneWidget);
      expect(find.textContaining('Задача 1 '), findsOneWidget);

      await tapFilter(tester, MyTasksFilter.group);
      expect(api.myCalls.last.kind, 'GROUP');
      expect(find.textContaining('Задача 3 '), findsOneWidget);
      expect(find.textContaining('Задача 1 '), findsNothing);
    });

    testWidgets('should_ask_for_finished_tasks_when_done_is_tapped', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [
          studentTask(1),
          studentTask(2, status: TaskStatus.done),
        ],
      );
      await pumpTasks(tester, api);

      await tapFilter(tester, MyTasksFilter.finished);

      expect(api.myCalls.last, (kind: null, done: true, page: 0, size: 20));
      expect(find.textContaining('Задача 2 '), findsOneWidget);
      expect(find.textContaining('Задача 1 '), findsNothing);
      // A finished task has no status button.
      expect(find.byKey(AdvanceButton.keyOf(2)), findsNothing);
    });

    testWidgets('should_show_empty_state_of_the_filter_when_nothing_matches', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)]);
      await pumpTasks(tester, api);

      await tapFilter(tester, MyTasksFilter.finished);

      expect(find.text('Задач нет'), findsOneWidget);
    });
  });

  group('paging', () {
    FakeTasksApi apiWith25() =>
        FakeTasksApi(mine: [for (var id = 1; id <= 25; id++) studentTask(id)]);

    testWidgets('should_load_the_next_page_when_show_more_is_tapped', (
      tester,
    ) async {
      final api = apiWith25();
      await pumpTasks(tester, api);
      await tester.scrollUntilVisible(
        find.byKey(LoadMoreFooter.buttonKey),
        400,
        scrollable: taskList,
      );
      expect(find.text('Показать ещё'), findsOneWidget);
      expect(api.myCalls, hasLength(1));

      await tester.tap(find.byKey(LoadMoreFooter.buttonKey));
      await settle(tester);

      expect(api.myCalls.last.page, 1);
      await tester.scrollUntilVisible(
        find.byKey(const ValueKey('task.25')),
        400,
        scrollable: taskList,
      );
      expect(find.byKey(LoadMoreFooter.buttonKey), findsNothing);
    });

    testWidgets('should_keep_the_loaded_tasks_when_show_more_fails', (
      tester,
    ) async {
      final api = apiWith25();
      await pumpTasks(tester, api);
      await tester.scrollUntilVisible(
        find.byKey(LoadMoreFooter.buttonKey),
        400,
        scrollable: taskList,
      );

      api.myError = const ApiException(message: 'Нет соединения');
      await tester.tap(find.byKey(LoadMoreFooter.buttonKey));
      await settle(tester);

      expect(find.text('Нет соединения'), findsOneWidget);
      expect(find.text('Повторить'), findsOneWidget);
      // The 20 loaded tasks are still there, the last one just above.
      expect(find.byKey(const ValueKey('task.20')), findsOneWidget);
    });
  });

  group('status button', () {
    testWidgets('should_take_the_task_into_work_when_the_button_is_tapped', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)]);
      await pumpTasks(tester, api);
      expect(find.text('Взять в работу'), findsOneWidget);

      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await settle(tester);

      expect(api.advanceCalls, [1]);
      expect(find.text('Задача взята в работу'), findsOneWidget);
      expect(find.text('В процессе'), findsOneWidget);
      expect(find.text('Сдать на проверку'), findsOneWidget);
    });

    testWidgets('should_hand_in_the_task_when_it_is_in_progress', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [studentTask(1, status: TaskStatus.inProgress)],
      );
      await pumpTasks(tester, api);

      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await waitForSheet(tester);
      // «Сдать на проверку» asks for a link and a comment first.
      expect(api.advanceCalls, isEmpty);
      expect(find.byType(SubmitWorkSheet), findsOneWidget);

      await tester.tap(find.byKey(SubmitWorkSheet.submitButton));
      await waitForSheet(tester);

      expect(api.submissions.single.isEmpty, isTrue);
      expect(find.byType(SubmitWorkSheet), findsNothing);
      expect(find.text('Задача сдана на проверку'), findsOneWidget);
      expect(find.text('На проверке'), findsOneWidget);
      // Waiting for the teacher: no button any more.
      expect(find.byKey(AdvanceButton.keyOf(1)), findsNothing);
    });

    testWidgets('should_send_the_link_and_comment_when_handing_in', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [studentTask(1, status: TaskStatus.inProgress)],
      );
      await pumpTasks(tester, api);
      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await waitForSheet(tester);

      await tester.enterText(
        find.byKey(SubmitWorkSheet.linkField),
        ' https://github.com/timur/sql ',
      );
      await tester.enterText(
        find.byKey(SubmitWorkSheet.commentField),
        'Проверьте пятый запрос',
      );
      await tester.tap(find.byKey(SubmitWorkSheet.submitButton));
      await waitForSheet(tester);

      final sent = api.submissions.single;
      expect(sent.link, 'https://github.com/timur/sql');
      expect(sent.comment, 'Проверьте пятый запрос');
      expect(find.text('На проверке'), findsOneWidget);
    });

    testWidgets('should_keep_the_sheet_open_when_the_link_is_not_web', (
      tester,
    ) async {
      final api = FakeTasksApi(
        mine: [studentTask(1, status: TaskStatus.inProgress)],
      );
      await pumpTasks(tester, api);
      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await waitForSheet(tester);

      await tester.enterText(
        find.byKey(SubmitWorkSheet.linkField),
        'javascript:alert(1)',
      );
      await tester.tap(find.byKey(SubmitWorkSheet.submitButton));
      await waitForSheet(tester);

      expect(api.advanceCalls, isEmpty);
      expect(
        find.text('Ссылка должна начинаться с https:// или http://'),
        findsOneWidget,
      );
    });

    testWidgets('should_show_the_server_refusal_inside_the_sheet', (
      tester,
    ) async {
      final api =
          FakeTasksApi(mine: [studentTask(1, status: TaskStatus.inProgress)])
            ..advanceError = const ApiException(
              message: 'Ссылка на работу должна быть адресом вида https://…',
            );
      await pumpTasks(tester, api);
      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await waitForSheet(tester);

      await tester.tap(find.byKey(SubmitWorkSheet.submitButton));
      await waitForSheet(tester);

      expect(find.byType(SubmitWorkSheet), findsOneWidget);
      expect(
        find.text('Ссылка на работу должна быть адресом вида https://…'),
        findsOneWidget,
      );
    });

    testWidgets('should_finish_a_personal_task_without_review', (tester) async {
      final api = FakeTasksApi(
        mine: [
          studentTask(
            1,
            kind: TaskKind.personal,
            status: TaskStatus.inProgress,
          ),
        ],
      );
      await pumpTasks(tester, api);
      expect(find.text('Завершить'), findsOneWidget);

      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await settle(tester);

      expect(find.text('Задача завершена'), findsOneWidget);
      // The list shows open tasks: a finished one is gone from «Все».
      expect(find.byType(TaskTile), findsNothing);
    });

    testWidgets('should_show_a_spinner_and_ignore_taps_while_it_is_saving', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)])
        ..advanceGate = Completer<void>();
      await pumpTasks(tester, api);

      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await tester.pump();
      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await tester.pump();

      expect(find.byType(CircularProgressIndicator), findsOneWidget);
      expect(api.advanceCalls, [1]);

      api.advanceGate!.complete();
      await settle(tester);
      expect(find.byType(CircularProgressIndicator), findsNothing);
    });

    testWidgets('should_show_snackbar_and_keep_the_button_when_it_fails', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)])
        ..advanceError = const ApiException(message: 'Задача уже изменена');
      await pumpTasks(tester, api);

      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await settle(tester);

      expect(find.text('Задача уже изменена'), findsOneWidget);
      expect(find.byKey(AdvanceButton.keyOf(1)), findsOneWidget);
      expect(find.text('Не начато'), findsOneWidget);
    });

    testWidgets('should_not_open_the_task_when_the_button_is_tapped', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)]);
      await pumpTasks(tester, api);

      await tester.tap(find.byKey(AdvanceButton.keyOf(1)));
      await settle(tester);

      expect(find.byType(TaskDetailsScreen), findsNothing);
    });
  });

  group('new personal task', () {
    Future<void> openSheet(WidgetTester tester) async {
      await tester.tap(find.byKey(MyTasksView.createButton));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 500));
    }

    testWidgets('should_ask_for_a_title_when_the_form_is_sent_empty', (
      tester,
    ) async {
      final api = FakeTasksApi();
      await pumpTasks(tester, api);
      await openSheet(tester);

      await tester.tap(find.byKey(CreateTaskSheet.submitButton));
      await tester.pump();

      expect(find.text('Введите название задачи'), findsOneWidget);
      expect(api.created, isEmpty);
    });

    testWidgets('should_create_the_task_and_show_it_in_the_list', (
      tester,
    ) async {
      final api = FakeTasksApi(mine: [studentTask(1)]);
      await pumpTasks(tester, api);
      await openSheet(tester);

      await tester.enterText(
        find.byKey(CreateTaskSheet.titleField),
        '  Купить учебник  ',
      );
      await tester.enterText(
        find.byKey(CreateTaskSheet.descriptionField),
        'В библиотеке',
      );
      await tester.tap(find.byKey(CreateTaskSheet.submitButton));
      await settle(tester);
      await tester.pump(const Duration(milliseconds: 500));

      expect(api.created.single.title, 'Купить учебник');
      expect(api.created.single.description, 'В библиотеке');
      expect(api.created.single.deadline, isNull);
      expect(find.byType(CreateTaskSheet), findsNothing);
      expect(find.text('Задача создана'), findsOneWidget);
      expect(find.text('Купить учебник'), findsOneWidget);
    });

    testWidgets('should_send_the_chosen_deadline_with_the_task', (
      tester,
    ) async {
      final api = FakeTasksApi();
      await pumpTasks(tester, api);
      await openSheet(tester);
      expect(find.text('Срок: не задан'), findsOneWidget);

      await tester.tap(find.byKey(CreateTaskSheet.deadlineButton));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      await tester.tap(find.text('OK')); // date: tomorrow
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      await tester.tap(find.text('OK')); // time: 18:00
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));

      expect(find.textContaining('18:00'), findsOneWidget);
      await tester.enterText(find.byKey(CreateTaskSheet.titleField), 'Отчёт');
      await tester.tap(find.byKey(CreateTaskSheet.submitButton));
      await settle(tester);

      final deadline = api.created.single.deadline!;
      expect(deadline.hour, 18);
      expect(deadline.minute, 0);
      expect(deadline.isAfter(DateTime.now()), isTrue);
    });

    testWidgets('should_forget_the_deadline_when_it_is_cleared', (
      tester,
    ) async {
      final api = FakeTasksApi();
      await pumpTasks(tester, api);
      await openSheet(tester);
      await tester.tap(find.byKey(CreateTaskSheet.deadlineButton));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      await tester.tap(find.text('OK'));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      await tester.tap(find.text('OK'));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));

      await tester.tap(find.byKey(CreateTaskSheet.clearDeadlineButton));
      await tester.pump();

      expect(find.text('Срок: не задан'), findsOneWidget);
      expect(find.byKey(CreateTaskSheet.clearDeadlineButton), findsNothing);
    });

    testWidgets('should_not_open_the_keyboard_again_after_the_deadline', (
      tester,
    ) async {
      // A closed picker gives the focus back to the field that had it: on a
      // phone the keyboard came up over the form after every deadline.
      await pumpTasks(tester, FakeTasksApi());
      await openSheet(tester);
      await tester.showKeyboard(find.byKey(CreateTaskSheet.titleField));
      final title = tester
          .widget<EditableText>(
            find.descendant(
              of: find.byKey(CreateTaskSheet.titleField),
              matching: find.byType(EditableText),
            ),
          )
          .focusNode;
      expect(title.hasFocus, isTrue);

      await tester.tap(find.byKey(CreateTaskSheet.deadlineButton));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      await tester.tap(find.text('OK'));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));
      await tester.tap(find.text('OK'));
      await tester.pump();
      await tester.pump(const Duration(milliseconds: 400));

      expect(find.textContaining('18:00'), findsOneWidget);
      expect(title.hasFocus, isFalse);
      expect(tester.testTextInput.isVisible, isFalse);
    });

    testWidgets('should_show_field_error_under_the_title_when_server_rejects', (
      tester,
    ) async {
      final api = FakeTasksApi()
        ..createError = const ApiException(
          message: 'Ошибка валидации',
          statusCode: 400,
          fieldErrors: {'title': 'размер должен быть от 1 до 200'},
        );
      await pumpTasks(tester, api);
      await openSheet(tester);

      await tester.enterText(find.byKey(CreateTaskSheet.titleField), 'Отчёт');
      await tester.tap(find.byKey(CreateTaskSheet.submitButton));
      await settle(tester);

      expect(find.text('размер должен быть от 1 до 200'), findsOneWidget);
      // The sheet stays open with the typed text; nothing else is shown.
      expect(find.text('Ошибка валидации'), findsNothing);
      expect(find.byType(CreateTaskSheet), findsOneWidget);
    });

    testWidgets(
      'should_show_the_message_in_the_sheet_when_the_server_is_down',
      (tester) async {
        final api = FakeTasksApi()
          ..createError = const ApiException(message: 'Сервер не отвечает');
        await pumpTasks(tester, api);
        await openSheet(tester);

        await tester.enterText(find.byKey(CreateTaskSheet.titleField), 'Отчёт');
        await tester.tap(find.byKey(CreateTaskSheet.submitButton));
        await settle(tester);

        expect(find.text('Сервер не отвечает'), findsOneWidget);
        expect(find.byType(CreateTaskSheet), findsOneWidget);
        expect(api.created, isEmpty);
      },
    );
  });
}
