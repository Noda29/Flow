import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/auth/user.dart';
import '../../../core/widgets/async_state_view.dart';
import '../application/dashboard_providers.dart';
import '../data/models/dashboard.dart';
import 'widgets/dashboard_cards.dart';

/// «Главная» (docs/design/dashboard.jpg). Every block comes from one request,
/// `GET /api/dashboard`; the role decides which blocks the server sends
/// (`sections`), the screen only lays them out, as on the web.
class DashboardScreen extends ConsumerWidget {
  const DashboardScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final value = ref.watch(dashboardProvider);
    return Scaffold(
      appBar: AppBar(title: const Text('Главная')),
      body: AsyncStateView<Dashboard>(
        value: value,
        loading: const DashboardSkeleton(),
        onRetry: () => ref.invalidate(dashboardProvider),
        data: (d) => RefreshIndicator(
          onRefresh: () async {
            ref.invalidate(dashboardProvider);
            try {
              await ref.read(dashboardProvider.future);
            } catch (_) {
              // The error state is shown by AsyncStateView.
            }
          },
          child: _DashboardList(dashboard: d),
        ),
      ),
    );
  }
}

class _DashboardList extends StatelessWidget {
  const _DashboardList({required this.dashboard});

  final Dashboard dashboard;

  @override
  Widget build(BuildContext context) {
    final d = dashboard;
    final role = UserRole.fromCode(d.role);
    final hasSchedule = d.has('SCHEDULE');
    final progress = ProgressCard(
      progress: d.monthProgress,
      showMore: role.canAccess(AppArea.progress),
    );
    final cards = <Widget>[
      HeroCard(
        firstName: d.firstName,
        showLearning: role.canAccess(AppArea.learning),
      ),
      if (hasSchedule)
        ScheduleCard(
          lessons: d.todaySchedule,
          showMore: role.canAccess(AppArea.learning),
        )
      else
        progress,
      if (d.has('MY_TASKS')) MyTasksCard(tasks: d.myTasks),
      if (d.has('AUTHORED_TASKS')) AuthoredTasksCard(tasks: d.authoredTasks),
      if (d.has('CHATS')) ChatsCard(chats: d.chats),
      if (d.has('UPCOMING')) EventsCard(events: d.upcoming),
      if (hasSchedule && d.has('PROGRESS')) progress,
      // The assistant is a student screen (AppArea.assistant).
      if (role.canAccess(AppArea.assistant))
        AssistantBanner(highRisk: d.has('RISKS') ? d.highRiskTasks : 0),
    ];
    return ListView.separated(
      physics: const AlwaysScrollableScrollPhysics(),
      padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
      itemCount: cards.length,
      separatorBuilder: (_, _) => const SizedBox(height: 16),
      itemBuilder: (_, i) => cards[i],
    );
  }
}
