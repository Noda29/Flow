import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/widgets/async_state_view.dart';
import '../application/tasks_providers.dart';
import '../data/models/authored_task.dart';
import 'task_details_screen.dart';
import 'widgets/load_more_footer.dart';
import 'widgets/task_tile.dart';

/// «Задачи группам» of a teacher: the tasks he has set and how many works
/// wait for a check. Tapping a task opens the works to accept and grade.
class AuthoredTasksView extends ConsumerWidget {
  const AuthoredTasksView({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final value = ref.watch(authoredTasksProvider);

    return Scaffold(
      appBar: AppBar(title: const Text('Задачи группам')),
      body: AsyncStateView<TaskPage<AuthoredTask>>(
        value: value,
        isEmpty: (page) => page.items.isEmpty,
        emptyTitle: 'Вы ещё не создавали задач',
        emptyMessage: 'Задачи группам создаются в веб-версии FLOW.',
        emptyIcon: Icons.checklist,
        onRetry: () => ref.invalidate(authoredTasksProvider),
        data: (page) => RefreshIndicator(
          onRefresh: () async {
            ref.invalidate(authoredTasksProvider);
            try {
              await ref.read(authoredTasksProvider.future);
            } catch (_) {
              // The error state is shown by the list itself.
            }
          },
          child: ListView.separated(
            physics: const AlwaysScrollableScrollPhysics(),
            padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
            itemCount: page.items.length + 1,
            separatorBuilder: (_, _) => const SizedBox(height: 12),
            itemBuilder: (context, index) {
              if (index == page.items.length) {
                return LoadMoreFooter(
                  page: page,
                  onLoad: () =>
                      ref.read(authoredTasksProvider.notifier).loadMore(),
                );
              }
              final task = page.items[index];
              return AuthoredTaskTile(
                key: ValueKey('authored.${task.taskId}'),
                task: task,
                onOpen: () =>
                    Navigator.of(context)
                        .push(TaskDetailsScreen.route(task.taskId)),
              );
            },
          ),
        ),
      ),
    );
  }
}
