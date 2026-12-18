import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../application/assistant_providers.dart';
import '../../data/models/study_plan.dart';
import 'assistant_widgets.dart';
import 'fresh_state_view.dart';
import 'reason_chips.dart';

/// «План учёбы»: order (by risk / by deadline), number of days and tasks
/// per day; any change reloads `GET /api/assistant/plan`.
class PlanCard extends ConsumerWidget {
  const PlanCard({super.key});

  static const List<int> dayOptions = [3, 7, 14];
  static const List<int> perDayOptions = [1, 2, 3];

  static Key modeKey(PlanMode mode) => Key('assistant.plan.mode.${mode.code}');
  static Key daysKey(int days) => Key('assistant.plan.days.$days');
  static Key perDayKey(int perDay) => Key('assistant.plan.perDay.$perDay');

  @override
  Widget build(BuildContext context, WidgetRef ref) {
    final params = ref.watch(planParamsProvider);
    final notifier = ref.read(planParamsProvider.notifier);
    final text = Theme.of(context).textTheme;

    return FlowCard(
      title: 'План учёбы',
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Wrap(
            spacing: 8,
            runSpacing: 8,
            children: [
              for (final mode in PlanMode.values)
                Semantics(
                  selected: mode == params.mode,
                  child: FlowButton(
                    key: modeKey(mode),
                    label: mode.label,
                    size: FlowButtonSize.sm,
                    variant: mode == params.mode
                        ? FlowButtonVariant.primary
                        : FlowButtonVariant.outline,
                    onPressed: () => notifier.setMode(mode),
                  ),
                ),
            ],
          ),
          const SizedBox(height: 12),
          _OptionRow(
            label: 'Дней',
            options: dayOptions,
            selected: params.days,
            keyOf: daysKey,
            onSelected: notifier.setDays,
          ),
          const SizedBox(height: 8),
          _OptionRow(
            label: 'Задач в день',
            options: perDayOptions,
            selected: params.perDay,
            keyOf: perDayKey,
            onSelected: notifier.setPerDay,
          ),
          const SizedBox(height: 12),
          FreshStateView<StudyPlan>(
            value: ref.watch(studyPlanProvider),
            isEmpty: (plan) => plan.isEmpty,
            emptyTitle: 'Планировать нечего',
            emptyMessage: 'Открытых задач нет.',
            emptyIcon: Icons.event_available_outlined,
            onRetry: () => ref.invalidate(studyPlanProvider),
            loading: const CardSkeleton(rows: 2),
            data: (plan) => _PlanView(plan, textTheme: text),
          ),
        ],
      ),
    );
  }
}

class _OptionRow extends StatelessWidget {
  const _OptionRow({
    required this.label,
    required this.options,
    required this.selected,
    required this.keyOf,
    required this.onSelected,
  });

  final String label;
  final List<int> options;
  final int selected;
  final Key Function(int value) keyOf;
  final ValueChanged<int> onSelected;

  @override
  Widget build(BuildContext context) {
    return Wrap(
      spacing: 6,
      runSpacing: 6,
      crossAxisAlignment: WrapCrossAlignment.center,
      children: [
        Text('$label:', style: Theme.of(context).textTheme.bodySmall),
        for (final value in options)
          ChoiceChip(
            key: keyOf(value),
            label: Text('$value'),
            selected: value == selected,
            showCheckmark: false,
            visualDensity: VisualDensity.compact,
            selectedColor: AppColors.primarySoft,
            onSelected: (_) => onSelected(value),
          ),
      ],
    );
  }
}

class _PlanView extends StatelessWidget {
  const _PlanView(this.plan, {required this.textTheme});

  final StudyPlan plan;
  final TextTheme textTheme;

  @override
  Widget build(BuildContext context) {
    final heading = textTheme.labelMedium?.copyWith(
      color: AppColors.mutedForeground,
    );
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        for (final day in plan.busyDays) ...[
          Text(
            day.day == null ? 'Без даты' : formatPlanDay(day.day!),
            style: heading,
          ),
          const SizedBox(height: 6),
          for (final entry in day.entries) ...[
            _EntryRow(entry),
            const SizedBox(height: 6),
          ],
          const SizedBox(height: 6),
        ],
        if (plan.unplanned.isNotEmpty) ...[
          Text('Не поместилось в план', style: heading),
          const SizedBox(height: 6),
          for (final entry in plan.unplanned) ...[
            _EntryRow(entry),
            const SizedBox(height: 6),
          ],
        ],
      ],
    );
  }
}

class _EntryRow extends StatelessWidget {
  const _EntryRow(this.entry);

  final PlanEntry entry;

  @override
  Widget build(BuildContext context) {
    final badges = [
      if (entry.risk != null) RiskBadge(entry.risk!),
      if (!entry.fitsBeforeDeadline)
        const FlowBadge(label: 'Не успеть до срока', tone: FlowTone.red),
      if (entry.deadline != null) DeadlineBadge(entry.deadline!),
    ];
    return SurfaceRow(
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Text(
            entry.title,
            style: Theme.of(context).textTheme.bodyMedium,
            maxLines: 2,
            overflow: TextOverflow.ellipsis,
          ),
          if (badges.isNotEmpty) ...[
            const SizedBox(height: 6),
            Wrap(spacing: 6, runSpacing: 6, children: badges),
          ],
          if (entry.reasons.isNotEmpty) ...[
            const SizedBox(height: 6),
            ReasonChips(entry.reasons),
          ],
        ],
      ),
    );
  }
}
