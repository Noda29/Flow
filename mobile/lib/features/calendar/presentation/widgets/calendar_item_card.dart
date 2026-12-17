import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../../../core/widgets/flow_card.dart';
import '../../data/models/calendar_item.dart';
import '../calendar_format.dart';

/// One row of a day: when, what kind, the title and the beginning of the
/// description. A tap opens it in full.
class CalendarItemCard extends StatelessWidget {
  const CalendarItemCard({super.key, required this.item, required this.onTap});

  final CalendarItem item;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    final description = item.description;
    final card = FlowCard(
      onTap: onTap,
      padding: const EdgeInsets.all(14),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.start,
        children: [
          Wrap(
            spacing: 8,
            runSpacing: 6,
            crossAxisAlignment: WrapCrossAlignment.center,
            children: [
              Text(
                formatWhen(item),
                style: text.labelLarge?.copyWith(
                  color: AppColors.mutedForeground,
                ),
              ),
              FlowBadge(label: kindLabel(item), tone: kindTone(item)),
            ],
          ),
          const SizedBox(height: 6),
          Text(
            item.title,
            style: text.titleSmall,
            maxLines: 3,
            overflow: TextOverflow.ellipsis,
          ),
          if (description != null) ...[
            const SizedBox(height: 4),
            Text(
              description,
              style: text.bodySmall?.copyWith(color: AppColors.mutedForeground),
              maxLines: 2,
              overflow: TextOverflow.ellipsis,
            ),
          ],
        ],
      ),
    );
    // A screen reader calls the row a button: FlowCard itself does not say
    // that it can be pressed.
    return Semantics(container: true, button: true, child: card);
  }
}
