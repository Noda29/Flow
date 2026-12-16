import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/async_state_view.dart';
import '../../../core/widgets/flow_button.dart';
import '../application/tasks_providers.dart';
import '../data/models/student_task.dart';
import 'task_details_screen.dart';
import 'widgets/create_task_sheet.dart';
import 'widgets/load_more_footer.dart';
import 'widgets/task_tile.dart';

/// «Мои задачи» of a student: five filters, pages of 20, pull to refresh,
/// «Новая задача» in the app bar. Tapping a task opens it.
class MyTasksView extends ConsumerWidget {
  const MyTasksView({super.key});

  static const Key createButton = Key('tasks.create');
  static const Key filterBar = Key('tasks.filters');
  static Key filterKey(MyTasksFilter filter) =>
      Key('tasks.filter.${filter.name}');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final filter = ref.watch(myTasksFilterProvider);

    return Scaffold(
      appBar: AppBar(
        title: const Text('Мои задачи'),
        actions: [
          IconButton(
            key: createButton,
            tooltip: 'Новая задача',
            icon: const Icon(Icons.add_circle_outline),
            onPressed: () => showCreateTaskSheet(context),
          ),
          const SizedBox(width: 4),
        ],
      ),
      body: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          _FilterBar(selected: filter),
          Expanded(child: _TasksBody(filter: filter)),
        ],
      ),
    );
  }
}

/// The filters scroll sideways: five buttons do not fit a 360 px phone.
class _FilterBar extends ConsumerWidget {
  const _FilterBar({required this.selected});

  final MyTasksFilter selected;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return SizedBox(
      height: 48,
      child: ListView.separated(
        key: MyTasksView.filterBar,
        scrollDirection: Axis.horizontal,
        padding: const EdgeInsets.fromLTRB(16, 4, 16, 8),
        itemCount: MyTasksFilter.values.length,
        separatorBuilder: (_, _) => const SizedBox(width: 8),
        itemBuilder: (context, index) {
          final filter = MyTasksFilter.values[index];
          final isSelected = filter == selected;
          return Semantics(
            selected: isSelected,
            child: FlowButton(
              key: MyTasksView.filterKey(filter),
              label: filter.label,
              size: FlowButtonSize.sm,
              variant: isSelected
                  ? FlowButtonVariant.primary
                  : FlowButtonVariant.outline,
              onPressed: () =>
                  ref.read(myTasksFilterProvider.notifier).set(filter),
            ),
          );
        },
      ),
    );
  }
}

class _TasksBody extends ConsumerWidget {
  const _TasksBody({required this.filter});

  final MyTasksFilter filter;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final value = ref.watch(myTasksProvider(filter));

    return AsyncStateView<TaskPage<StudentTask>>(
      value: value,
      isEmpty: (page) => page.items.isEmpty,
      emptyTitle: 'Задач нет',
      emptyMessage:
          'Создайте личную задачу или дождитесь задания от преподавателя.',
      emptyIcon: Icons.checklist,
      onRetry: () => ref.invalidate(myTasksProvider(filter)),
      data: (page) => RefreshIndicator(
        onRefresh: () async {
          ref.invalidate(myTasksProvider(filter));
          try {
            await ref.read(myTasksProvider(filter).future);
          } catch (_) {
            // The error state is shown by the list itself.
          }
        },
        child: ListView.separated(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(16, 0, 16, 24),
          itemCount: page.items.length + 1,
          separatorBuilder: (_, _) => const SizedBox(height: 12),
          itemBuilder: (context, index) {
            if (index == page.items.length) {
              return LoadMoreFooter(
                page: page,
                onLoad: () =>
                    ref.read(myTasksProvider(filter).notifier).loadMore(),
              );
            }
            final task = page.items[index];
            return TaskTile(
              key: ValueKey('task.${task.taskId}'),
              task: task,
              onOpen: () =>
                  Navigator.of(context)
                      .push(TaskDetailsScreen.route(task.taskId)),
            );
          },
        ),
      ),
    );
  }
}
