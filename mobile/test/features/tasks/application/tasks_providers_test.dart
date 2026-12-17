import 'dart:async';

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/features/tasks/application/tasks_providers.dart';
import 'package:flow_mobile/features/tasks/data/models/new_personal_task.dart';
import 'package:flow_mobile/features/tasks/data/models/task_kind.dart';
import 'package:flow_mobile/features/tasks/data/tasks_api.dart';
import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:flutter_test/flutter_test.dart';

import '../fake_tasks_api.dart';

void main() {
  ProviderContainer containerFor(FakeTasksApi api) => ProviderContainer.test(
    overrides: [tasksApiProvider.overrideWithValue(api)],
  );

  /// 25 open tasks: ids 1..25, so the list has two pages of 20.
  FakeTasksApi apiWith25Tasks() =>
      FakeTasksApi(mine: [for (var id = 1; id <= 25; id++) studentTask(id)]);

  group('MyTasksFilter', () {
    test('should_ask_for_open_tasks_when_a_kind_filter_is_chosen', () {
      expect(MyTasksFilter.all.kind, isNull);
      expect(MyTasksFilter.all.done, isFalse);
      expect(MyTasksFilter.personal.kind, TaskKind.personal);
      expect(MyTasksFilter.teacher.kind, TaskKind.teacher);
      expect(MyTasksFilter.group.kind, TaskKind.group);
      expect([
        for (final f in MyTasksFilter.values.where(
          (f) => f != MyTasksFilter.finished,
        ))
          f.done,
      ], everyElement(isFalse));
    });

    test('should_ask_for_finished_tasks_of_any_kind_when_done_is_chosen', () {
      expect(MyTasksFilter.finished.kind, isNull);
      expect(MyTasksFilter.finished.done, isTrue);
    });

    test('should_start_on_all_when_the_screen_opens', () {
      final container = containerFor(FakeTasksApi())
        ..listen(myTasksFilterProvider, (_, _) {});

      expect(container.read(myTasksFilterProvider), MyTasksFilter.all);

      container.read(myTasksFilterProvider.notifier).set(MyTasksFilter.group);
      expect(container.read(myTasksFilterProvider), MyTasksFilter.group);
    });
  });

  group('TaskPage', () {
    test('should_point_to_the_next_page_when_the_loaded_pages_are_full', () {
      const page = TaskPage<int>(items: [1, 2, 3, 4], size: 2, total: 5);

      expect(page.nextPage, 2);
      expect(page.hasNext, isTrue);
    });

    test('should_have_no_next_page_when_everything_is_loaded', () {
      const page = TaskPage<int>(items: [1, 2], size: 20, total: 2);

      expect(page.hasNext, isFalse);
    });
  });

  group('MyTasksNotifier', () {
    test('should_load_the_first_page_of_the_chosen_filter', () async {
      final api = apiWith25Tasks();
      final provider = myTasksProvider(MyTasksFilter.all);
      final container = containerFor(api);
      container.listen(provider, (_, _) {});

      final page = await container.read(provider.future);

      expect(page.items, hasLength(20));
      expect(page.total, 25);
      expect(page.hasNext, isTrue);
      expect(api.myCalls.single, (kind: null, done: false, page: 0, size: 20));
    });

    test('should_keep_the_lists_of_two_filters_apart', () async {
      final api = FakeTasksApi(
        mine: [
          studentTask(1, kind: TaskKind.personal),
          studentTask(2, kind: TaskKind.teacher),
          studentTask(3, kind: TaskKind.group, status: TaskStatus.done),
        ],
      );
      final personal = myTasksProvider(MyTasksFilter.personal);
      final finished = myTasksProvider(MyTasksFilter.finished);
      final container = containerFor(api);
      container.listen(personal, (_, _) {});
      container.listen(finished, (_, _) {});

      final mine = await container.read(personal.future);
      final done = await container.read(finished.future);

      expect(mine.items.map((t) => t.taskId), [1]);
      expect(done.items.map((t) => t.taskId), [3]);
    });

    test('should_append_the_next_page_when_load_more_is_called', () async {
      final api = apiWith25Tasks();
      final provider = myTasksProvider(MyTasksFilter.all);
      final container = containerFor(api);
      container.listen(provider, (_, _) {});
      await container.read(provider.future);

      await container.read(provider.notifier).loadMore();

      final page = container.read(provider).requireValue;
      expect(page.items.map((t) => t.taskId), [
        for (var id = 1; id <= 25; id++) id,
      ]);
      expect(page.hasNext, isFalse);
      expect(page.loadingMore, isFalse);
      expect(api.myCalls.last.page, 1);
    });

    test(
      'should_not_repeat_a_task_when_the_list_shifted_between_pages',
      () async {
        final api = apiWith25Tasks();
        final provider = myTasksProvider(MyTasksFilter.all);
        final container = containerFor(api);
        container.listen(provider, (_, _) {});
        await container.read(provider.future);
        // A task is added on top while the student reads: page 1 now starts
        // with two tasks that page 0 has already shown.
        api.mine = [studentTask(99), ...api.mine];

        await container.read(provider.notifier).loadMore();

        final ids = container
            .read(provider)
            .requireValue
            .items
            .map((t) => t.taskId)
            .toList();
        expect(ids.toSet(), hasLength(ids.length));
        expect(ids, [for (var id = 1; id <= 25; id++) id]);
      },
    );

    test(
      'should_ignore_a_second_load_more_while_the_first_is_running',
      () async {
        final api = apiWith25Tasks();
        final provider = myTasksProvider(MyTasksFilter.all);
        final container = containerFor(api);
        container.listen(provider, (_, _) {});
        await container.read(provider.future);
        api.myGate = Completer<void>();

        final first = container.read(provider.notifier).loadMore();
        final second = container.read(provider.notifier).loadMore();
        expect(container.read(provider).requireValue.loadingMore, isTrue);
        api.myGate!.complete();
        await Future.wait([first, second]);

        expect(api.myCalls.where((c) => c.page == 1), hasLength(1));
        expect(container.read(provider).requireValue.items, hasLength(25));
      },
    );

    test(
      'should_keep_loaded_tasks_and_report_the_error_when_load_more_fails',
      () async {
        final api = apiWith25Tasks();
        final provider = myTasksProvider(MyTasksFilter.all);
        final container = containerFor(api);
        container.listen(provider, (_, _) {});
        await container.read(provider.future);
        api.myError = const ApiException(message: 'Сервер не отвечает');

        await container.read(provider.notifier).loadMore();

        var page = container.read(provider).requireValue;
        expect(page.items, hasLength(20));
        expect(page.loadMoreError, 'Сервер не отвечает');
        expect(page.loadingMore, isFalse);

        // «Повторить» works once the server is back.
        api.myError = null;
        await container.read(provider.notifier).loadMore();
        page = container.read(provider).requireValue;
        expect(page.items, hasLength(25));
        expect(page.loadMoreError, isNull);
      },
    );

    test('should_surface_the_error_when_the_first_page_fails', () async {
      final api = apiWith25Tasks()
        ..myError = const ApiException(message: 'Нет соединения');
      final provider = myTasksProvider(MyTasksFilter.all);
      final container = containerFor(api);
      container.listen(provider, (_, _) {});

      await expectLater(
        container.read(provider.future),
        throwsA(isA<ApiException>()),
      );

      expect(container.read(provider).hasError, isTrue);
    });
  });

  group('TaskActions', () {
    test('should_reload_the_task_and_the_lists_after_advance', () async {
      final api = FakeTasksApi(mine: [studentTask(1)]);
      final list = myTasksProvider(MyTasksFilter.all);
      final details = taskDetailsProvider(1);
      final container = containerFor(api);
      container.listen(list, (_, _) {});
      container.listen(details, (_, _) {});
      await container.read(list.future);
      await container.read(details.future);

      await container.read(taskActionsProvider).advance(1);

      expect(api.advanceCalls, [1]);
      final reloaded = await container.read(list.future);
      expect(reloaded.items.single.status, TaskStatus.inProgress);
      final task = await container.read(details.future);
      expect(task.assignmentOf(4)?.status, TaskStatus.inProgress);
    });

    test('should_reload_the_list_after_a_personal_task_is_created', () async {
      final api = FakeTasksApi(mine: [studentTask(1)]);
      final list = myTasksProvider(MyTasksFilter.all);
      final container = containerFor(api);
      container.listen(list, (_, _) {});
      await container.read(list.future);

      await container
          .read(taskActionsProvider)
          .createPersonal(const NewPersonalTask(title: 'Новая'));

      final page = await container.read(list.future);
      expect(page.items.map((t) => t.title), ['Новая', studentTask(1).title]);
    });

    test('should_pass_the_error_on_when_a_command_fails', () async {
      final api = FakeTasksApi(mine: [studentTask(1)])
        ..advanceError = const ApiException(message: 'Недостаточно прав');
      final container = containerFor(api);

      await expectLater(
        container.read(taskActionsProvider).advance(1),
        throwsA(
          isA<ApiException>().having(
            (e) => e.message,
            'message',
            'Недостаточно прав',
          ),
        ),
      );
    });
  });
}
