import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/api/page_response.dart';
import '../data/models/authored_task.dart';
import '../data/models/new_personal_task.dart';
import '../data/models/student_task.dart';
import '../data/models/submission.dart';
import '../data/models/task_details.dart';
import '../data/models/task_kind.dart';
import '../data/tasks_api.dart';

/// No automatic retry: the screen shows ErrorView with «Повторить» at once
/// (and pull-to-refresh does not hang while Riverpod retries in background).
Duration? _noRetry(int retryCount, Object error) => null;

/// Filters of «Мои задачи»: the same five as on the web.
/// «Выполненные» asks for finished tasks, the others for unfinished ones.
enum MyTasksFilter {
  all('Все', done: false),
  personal('Мои задачи', kind: TaskKind.personal, done: false),
  teacher('От преподавателя', kind: TaskKind.teacher, done: false),
  group('Групповые', kind: TaskKind.group, done: false),
  finished('Выполненные', done: true);

  const MyTasksFilter(this.label, {this.kind, required this.done});

  final String label;
  final TaskKind? kind;
  final bool done;
}

class MyTasksFilterNotifier extends Notifier<MyTasksFilter> {
  @override
  MyTasksFilter build() => MyTasksFilter.all;

  void set(MyTasksFilter filter) => state = filter;
}

final myTasksFilterProvider =
    NotifierProvider.autoDispose<MyTasksFilterNotifier, MyTasksFilter>(
      MyTasksFilterNotifier.new,
    );

/// The loaded part of a paginated task list and what is in flight.
class TaskPage<T> {
  const TaskPage({
    required this.items,
    required this.size,
    required this.total,
    this.loadingMore = false,
    this.loadMoreError,
  });

  final List<T> items;
  final int size;

  /// Items on the server for this list.
  final int total;
  final bool loadingMore;

  /// Error of the last «Показать ещё»; the loaded items stay on screen.
  final String? loadMoreError;

  bool get hasNext => items.length < total;

  /// Every page before the last one is full, so the items loaded so far
  /// tell which page comes next.
  int get nextPage => size <= 0 ? 0 : items.length ~/ size;

  TaskPage<T> copyWith({
    List<T>? items,
    int? total,
    bool? loadingMore,
    String? loadMoreError,
    bool clearLoadMoreError = false,
  }) => TaskPage<T>(
    items: items ?? this.items,
    size: size,
    total: total ?? this.total,
    loadingMore: loadingMore ?? this.loadingMore,
    loadMoreError: clearLoadMoreError
        ? null
        : (loadMoreError ?? this.loadMoreError),
  );
}

/// First page on build, next pages on [loadMore]. A reload (refresh, a
/// command on a task) starts again from page 0. Riverpod 3 makes a new
/// notifier on every rebuild and turns `ref.mounted` of the old one false,
/// so an answer that arrives after a reload is dropped instead of being
/// mixed into the new list.
abstract class PagedTasksNotifier<T> extends AsyncNotifier<TaskPage<T>> {
  /// One page of the list from the backend.
  Future<PageResponse<T>> fetchPage(int page, int size);

  int idOf(T item);

  @override
  Future<TaskPage<T>> build() async {
    final first = await fetchPage(0, TasksApi.pageSize);
    return TaskPage<T>(
      items: first.items,
      size: first.size > 0 ? first.size : TasksApi.pageSize,
      total: first.total,
    );
  }

  /// Appends the next page («Показать ещё»). A second call while the first
  /// is in flight is ignored; on an error the loaded items stay.
  Future<void> loadMore() async {
    final current = state.hasValue ? state.requireValue : null;
    if (current == null ||
        state.isLoading ||
        !current.hasNext ||
        current.loadingMore) {
      return;
    }
    state = AsyncData(
      current.copyWith(loadingMore: true, clearLoadMoreError: true),
    );
    try {
      final next = await fetchPage(current.nextPage, current.size);
      if (!ref.mounted) return;
      final latest = state.hasValue ? state.requireValue : current;
      final known = {for (final item in latest.items) idOf(item)};
      state = AsyncData(
        latest.copyWith(
          items: [
            ...latest.items,
            ...next.items.where((item) => !known.contains(idOf(item))),
          ],
          total: next.total,
          loadingMore: false,
        ),
      );
    } catch (error) {
      if (!ref.mounted) return;
      final latest = state.hasValue ? state.requireValue : current;
      state = AsyncData(
        latest.copyWith(
          loadingMore: false,
          loadMoreError: ApiException.messageOf(
            error,
            fallback: 'Не удалось загрузить ещё',
          ),
        ),
      );
    }
  }
}

/// «Мои задачи» of one filter. One provider instance per filter: switching
/// the filter never shows the items of the other one.
class MyTasksNotifier extends PagedTasksNotifier<StudentTask> {
  MyTasksNotifier(this.filter);

  final MyTasksFilter filter;

  @override
  Future<PageResponse<StudentTask>> fetchPage(int page, int size) => ref
      .read(tasksApiProvider)
      .myTasks(
        kind: filter.kind?.code,
        done: filter.done,
        page: page,
        size: size,
      );

  @override
  int idOf(StudentTask item) => item.taskId;
}

final myTasksProvider = AsyncNotifierProvider.autoDispose
    .family<MyTasksNotifier, TaskPage<StudentTask>, MyTasksFilter>(
      MyTasksNotifier.new,
      retry: _noRetry,
    );

/// Tasks the teacher has set, with the progress of submissions.
class AuthoredTasksNotifier extends PagedTasksNotifier<AuthoredTask> {
  @override
  Future<PageResponse<AuthoredTask>> fetchPage(int page, int size) =>
      ref.read(tasksApiProvider).authoredTasks(page: page, size: size);

  @override
  int idOf(AuthoredTask item) => item.taskId;
}

final authoredTasksProvider =
    AsyncNotifierProvider.autoDispose<
      AuthoredTasksNotifier,
      TaskPage<AuthoredTask>
    >(AuthoredTasksNotifier.new, retry: _noRetry);

/// One task with all its assignments.
final taskDetailsProvider = FutureProvider.autoDispose.family<TaskDetails, int>(
  (ref, taskId) => ref.watch(tasksApiProvider).details(taskId),
  retry: _noRetry,
);

/// Commands on tasks. Each one reloads the task and the lists afterwards
/// (the web does the same by invalidating its queries), and throws
/// [ApiException] for the screen to show.
class TaskActions {
  const TaskActions(this._ref);

  final Ref _ref;

  TasksApi get _api => _ref.read(tasksApiProvider);

  /// Student: take into work, then hand in (a personal task: finish); a
  /// [submission] goes with handing in.
  Future<void> advance(
    int taskId, {
    Submission submission = const Submission(),
  }) => _run(taskId, () => _api.advance(taskId, submission: submission));

  /// Teacher: accept a handed-in work.
  Future<void> accept(int taskId, int studentId) =>
      _run(taskId, () => _api.accept(taskId, studentId));

  /// Teacher: send a handed-in work back for revision.
  Future<void> sendBack(int taskId, int studentId) =>
      _run(taskId, () => _api.sendBack(taskId, studentId));

  /// Teacher: grade an accepted work (a second call corrects the score).
  Future<void> score(int taskId, int studentId, num score) =>
      _run(taskId, () => _api.score(taskId, studentId, score));

  /// Student: a new personal task.
  Future<void> createPersonal(NewPersonalTask task) async {
    await _api.createPersonal(task);
    _reloadLists();
  }

  Future<void> _run(int taskId, Future<TaskDetails> Function() command) async {
    await command();
    _ref.invalidate(taskDetailsProvider(taskId));
    _reloadLists();
  }

  void _reloadLists() {
    _ref
      ..invalidate(myTasksProvider)
      ..invalidate(authoredTasksProvider);
  }
}

final taskActionsProvider = Provider<TaskActions>(TaskActions.new);
