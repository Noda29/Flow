import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/auth/auth_notifier.dart';
import '../../../core/auth/user.dart';
import '../../../core/widgets/async_state_view.dart';
import 'authored_tasks_view.dart';
import 'my_tasks_view.dart';

/// «Задачи». The role decides what is shown (as on the web): a student sees
/// his assignments, a teacher the tasks he has set, other roles have none.
class TasksScreen extends ConsumerWidget {
  const TasksScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final role =
        ref.watch(authProvider.select((auth) => auth.user?.role)) ??
        UserRole.unknown;

    if (role.canAccess(AppArea.tasksMy)) return const MyTasksView();
    if (role.canAccess(AppArea.tasksAuthored)) return const AuthoredTasksView();
    return Scaffold(
      appBar: AppBar(title: const Text('Задачи')),
      body: const EmptyView(
        title: 'Для вашей роли задач нет',
        message: 'Задачи назначаются студентам и создаются преподавателями.',
        icon: Icons.checklist,
      ),
    );
  }
}
