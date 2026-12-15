import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../data/models/risk.dart';

/// Badge tone of a risk level (web `RISK_LEVELS`): low → green,
/// medium → orange, high → red.
FlowTone riskTone(RiskLevel level) => switch (level) {
  RiskLevel.low => FlowTone.green,
  RiskLevel.medium => FlowTone.orange,
  RiskLevel.high => FlowTone.red,
};

// Date formats are created once, on first use: top-level finals are lazy in
// Dart, so they pick up the `ru` locale that main.dart (or a test's setUpAll)
// sets before any screen is built.
final DateFormat _deadlineFormat = DateFormat('d MMM, HH:mm');
final DateFormat _planDayFormat = DateFormat('d MMMM, EEE');
final DateFormat _scoredAtFormat = DateFormat('dd.MM HH:mm');

/// `12 янв., 10:00` in the app locale (ru in the app, set in main.dart).
String formatDeadline(DateTime deadline) => _deadlineFormat.format(deadline);

/// `2 января, чт` for a plan day.
String formatPlanDay(DateTime day) => _planDayFormat.format(day);

/// `30.12 08:00`: when the risk was estimated.
String formatScoredAt(DateTime scoredAt) => _scoredAtFormat.format(scoredAt);

/// Risk level pill: «Высокий риск» in red.
class RiskBadge extends StatelessWidget {
  const RiskBadge(this.level, {super.key});

  final RiskLevel level;

  @override
  Widget build(BuildContext context) =>
      FlowBadge(label: level.label, tone: riskTone(level));
}

/// Deadline pill colored by how soon it is (`EntityStyles.deadlineTone`).
class DeadlineBadge extends StatelessWidget {
  const DeadlineBadge(this.deadline, {super.key});

  final DateTime deadline;

  @override
  Widget build(BuildContext context) => FlowBadge(
    icon: Icons.schedule,
    label: 'Срок: ${formatDeadline(deadline)}',
    tone: EntityStyles.deadlineTone(deadline),
  );
}

/// Skeleton rows inside a card. [LoadingView] is a ListView and cannot be
/// nested in the screen's ListView, so cards use this column instead.
class CardSkeleton extends StatelessWidget {
  const CardSkeleton({super.key, this.rows = 3, this.rowHeight = 56});

  final int rows;
  final double rowHeight;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: 'Загрузка',
      child: Column(
        children: [
          for (var i = 0; i < rows; i++) ...[
            if (i > 0) const SizedBox(height: 8),
            Skeleton(height: rowHeight),
          ],
        ],
      ),
    );
  }
}

/// White rounded row inside a card (`rounded-control bg-surface`).
class SurfaceRow extends StatelessWidget {
  const SurfaceRow({super.key, required this.child});

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return DecoratedBox(
      decoration: const BoxDecoration(
        color: AppColors.surface,
        borderRadius: AppRadii.controlRadius,
      ),
      child: Padding(padding: const EdgeInsets.all(12), child: child),
    );
  }
}
