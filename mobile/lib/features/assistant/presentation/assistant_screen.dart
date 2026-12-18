import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/theme/app_colors.dart';
import '../application/assistant_providers.dart';
import 'widgets/commands_card.dart';
import 'widgets/plan_card.dart';
import 'widgets/risk_radar_view.dart';
import 'widgets/risks_card.dart';

/// «Помощник Флоу». Students: ML risk of missing deadlines with its reasons,
/// a day-by-day study plan and the assistant's commands; each card loads on
/// its own and has its own loading / empty / error state.
/// Curators and administrators: the «Радар рисков» of their students.
class AssistantScreen extends ConsumerWidget {
  const AssistantScreen({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    if (seesRiskRadar(ref.watch(assistantRoleProvider))) {
      return Scaffold(
        appBar: AppBar(title: const Text('Радар рисков')),
        body: const RiskRadarView(),
      );
    }
    return Scaffold(
      appBar: AppBar(title: const Text('Помощник Флоу')),
      body: RefreshIndicator(
        onRefresh: () => _refresh(ref),
        child: ListView(
          physics: const AlwaysScrollableScrollPhysics(),
          padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
          children: const [
            _Intro(),
            SizedBox(height: 16),
            RisksCard(),
            SizedBox(height: 16),
            PlanCard(),
            SizedBox(height: 16),
            CommandsCard(),
          ],
        ),
      ),
    );
  }

  /// Reloads all three cards; errors stay on the cards (ErrorView).
  static Future<void> _refresh(WidgetRef ref) async {
    ref
      ..invalidate(risksProvider)
      ..invalidate(studyPlanProvider)
      ..invalidate(assistantCommandsProvider);
    await Future.wait<void>([
      ref.read(risksProvider.future).then((_) {}, onError: (_) {}),
      ref.read(studyPlanProvider.future).then((_) {}, onError: (_) {}),
      ref.read(assistantCommandsProvider.future).then((_) {}, onError: (_) {}),
    ]);
  }
}

class _Intro extends StatelessWidget {
  const _Intro();

  @override
  Widget build(BuildContext context) {
    return Row(
      children: [
        const DecoratedBox(
          decoration: BoxDecoration(
            color: AppColors.primarySoft,
            shape: BoxShape.circle,
          ),
          child: Padding(
            padding: EdgeInsets.all(12),
            child: Icon(Icons.auto_awesome, color: AppColors.primary),
          ),
        ),
        const SizedBox(width: 12),
        Expanded(
          child: Text(
            'Подскажу, какие задачи горят, и помогу распланировать неделю.',
            style: Theme.of(context).textTheme.bodyMedium
                ?.copyWith(color: AppColors.mutedForeground),
          ),
        ),
      ],
    );
  }
}
