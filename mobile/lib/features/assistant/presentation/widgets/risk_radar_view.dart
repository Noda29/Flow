import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../application/assistant_providers.dart';
import '../../data/models/risk_radar.dart';
import 'assistant_widgets.dart';
import 'fresh_state_view.dart';
import 'radar_student_card.dart';

/// «Радар рисков» for curators and administrators: counters that double as
/// a status filter, then one card per student, the most urgent first.
class RiskRadarView extends ConsumerWidget {
  const RiskRadarView({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final filter = ref.watch(radarFilterProvider);
    return RefreshIndicator(
      onRefresh: () async {
        ref.invalidate(riskRadarProvider);
        await ref.read(riskRadarProvider.future).then((_) {}, onError: (_) {});
      },
      child: ListView(
        physics: const AlwaysScrollableScrollPhysics(),
        padding: const EdgeInsets.fromLTRB(16, 8, 16, 24),
        children: [
          Text(
            'Кому из студентов нужна помощь и почему.',
            style: Theme.of(context).textTheme.bodyMedium
                ?.copyWith(color: AppColors.mutedForeground),
          ),
          const SizedBox(height: 16),
          FreshStateView<RiskRadar>(
            value: ref.watch(riskRadarProvider),
            isEmpty: (radar) => radar.students.isEmpty,
            emptyTitle: 'Студентов нет',
            emptyMessage: 'В ваших группах пока нет студентов.',
            emptyIcon: Icons.groups_outlined,
            onRetry: () => ref.invalidate(riskRadarProvider),
            loading: const CardSkeleton(rows: 4, rowHeight: 120),
            data: (radar) {
              final students = radar.filtered(filter);
              return Column(
                crossAxisAlignment: CrossAxisAlignment.stretch,
                children: [
                  _StatusFilter(summary: radar.summary, selected: filter),
                  const SizedBox(height: 16),
                  if (students.isEmpty)
                    const EmptyView(
                      title: 'Никого с таким статусом',
                      icon: Icons.filter_alt_off_outlined,
                    )
                  else
                    for (final (i, s) in students.indexed) ...[
                      if (i > 0) const SizedBox(height: 12),
                      RadarStudentCard(
                        s,
                        key: ValueKey('radar.student.${s.studentId}'),
                      ),
                    ],
                ],
              );
            },
          ),
        ],
      ),
    );
  }
}

/// Three counters (Критично / Внимание / Норма); tapping one keeps only its
/// students, tapping it again shows everyone.
class _StatusFilter extends ConsumerWidget {
  const _StatusFilter({required this.summary, required this.selected});

  final RadarSummary summary;
  final RadarStatus? selected;

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final text = Theme.of(context).textTheme;
    return Row(
      children: [
        for (final (i, status) in RadarStatus.values.indexed) ...[
          if (i > 0) const SizedBox(width: 8),
          Expanded(
            child: Semantics(
              selected: selected == status,
              button: true,
              child: FlowCard(
                key: ValueKey('radar.filter.${status.code}'),
                padding: const EdgeInsets.symmetric(
                  vertical: 12,
                  horizontal: 8,
                ),
                color: selected == status
                    ? radarTone(status).background
                    : AppColors.cardFill,
                onTap: () =>
                    ref.read(radarFilterProvider.notifier).toggle(status),
                child: Column(
                  children: [
                    Text(
                      '${summary.countOf(status)}',
                      style: text.headlineSmall?.copyWith(
                        color: radarTone(status).foreground,
                      ),
                    ),
                    Text(
                      status.label,
                      style: text.labelMedium,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ],
                ),
              ),
            ),
          ),
        ],
      ],
    );
  }
}
