import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';

/// Short phrases as compact gray pills that wrap onto new lines: why a task
/// is risky (`reasons`) or why a student is on the radar (`factors`).
/// Long phrases are cut with an ellipsis inside their pill.
class ReasonChips extends StatelessWidget {
  const ReasonChips(this.reasons, {super.key, this.label = 'Причины риска'});

  final List<String> reasons;

  /// Read by screen readers before the phrases.
  final String label;

  @override
  Widget build(BuildContext context) {
    if (reasons.isEmpty) return const SizedBox.shrink();
    return Semantics(
      label: label,
      container: true,
      child: Wrap(
        spacing: 6,
        runSpacing: 6,
        children: [
          for (final reason in reasons)
            FlowBadge(label: reason, tone: FlowTone.gray),
        ],
      ),
    );
  }
}
