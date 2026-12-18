import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/widgets/flow_card.dart';
import '../../application/assistant_providers.dart';
import '../../data/models/risk.dart';
import 'assistant_widgets.dart';
import 'fresh_state_view.dart';
import 'reason_chips.dart';

/// «Риск срыва дедлайнов»: open tasks with probability, level, deadline and
/// the reasons behind the estimate.
class RisksCard extends ConsumerWidget {
  const RisksCard({super.key});

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    return FlowCard(
      title: 'Риск срыва дедлайнов',
      child: FreshStateView<List<Risk>>(
        value: ref.watch(risksProvider),
        isEmpty: (risks) => risks.isEmpty,
        emptyTitle: 'Открытых задач нет',
        emptyMessage: 'Рисков нет: можно отдохнуть.',
        emptyIcon: Icons.celebration_outlined,
        onRetry: () => ref.invalidate(risksProvider),
        loading: const CardSkeleton(rowHeight: 88),
        data: (risks) => Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            for (final (i, risk) in risks.indexed) ...[
              if (i > 0) const SizedBox(height: 8),
              RiskTile(risk, key: ValueKey('risk.${risk.assignmentId}')),
            ],
          ],
        ),
      ),
    );
  }
}

class RiskTile extends StatelessWidget {
  const RiskTile(this.risk, {super.key});

  final Risk risk;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final tone = riskTone(risk.level);
    final scoredAt = risk.scoredAt;
    final explanation = [
      if (risk.scorer != null) 'Оценка: ${risk.scorer!.label}',
      if (scoredAt != null) 'обновлена ${formatScoredAt(scoredAt)}',
    ].join(' · ');

    return SurfaceRow(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Row(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Expanded(
                child: Text(
                  risk.title,
                  style: text.titleSmall,
                  maxLines: 2,
                  overflow: TextOverflow.ellipsis,
                ),
              ),
              const SizedBox(width: 8),
              Text(
                '${risk.percent}%',
                style: text.titleSmall?.copyWith(color: tone.foreground),
              ),
            ],
          ),
          const SizedBox(height: 8),
          Semantics(
            label: 'Вероятность сорвать срок ${risk.percent}%',
            child: ClipRRect(
              borderRadius: BorderRadius.circular(4),
              child: LinearProgressIndicator(
                value: risk.percent / 100,
                minHeight: 6,
                color: tone.foreground,
                backgroundColor: tone.background,
              ),
            ),
          ),
          const SizedBox(height: 8),
          Wrap(
            spacing: 6,
            runSpacing: 6,
            children: [
              RiskBadge(risk.level),
              if (risk.deadline != null) DeadlineBadge(risk.deadline!),
            ],
          ),
          if (risk.reasons.isNotEmpty) ...[
            const SizedBox(height: 8),
            ReasonChips(risk.reasons),
          ],
          if (explanation.isNotEmpty) ...[
            const SizedBox(height: 6),
            Text(
              explanation,
              style: text.bodySmall,
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
            ),
          ],
        ],
      ),
    );
  }
}
