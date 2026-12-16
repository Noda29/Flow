import 'package:material_ui/material_ui.dart';

import '../../../../core/theme/app_colors.dart';
import '../../../../core/widgets/flow_badge.dart';
import '../../application/calendar_days.dart';
import '../../data/models/calendar_item.dart';
import '../calendar_format.dart';
import 'calendar_item_card.dart';

/// A day: its header (today is marked) and the rows under it.
class DaySection extends StatelessWidget {
  const DaySection({
    super.key,
    required this.day,
    required this.isToday,
    required this.onOpen,
  });

  /// Key of the card of [item] (tests and `Scrollable.ensureVisible` find it).
  static Key itemKey(CalendarItem item) =>
      ValueKey('calendar.item.${item.key}');

  final CalendarDay day;
  final bool isToday;
  final void Function(CalendarItem item) onOpen;

  @override
  Widget build(BuildContext context) {
    final text = Theme.of(context).textTheme;
    return Padding(
      padding: const EdgeInsets.only(bottom: 12),
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          Padding(
            padding: const EdgeInsets.fromLTRB(4, 8, 4, 8),
            child: Semantics(
              header: true,
              child: Row(
                children: [
                  Flexible(
                    child: Text(
                      formatDayTitle(day.date),
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                      style: text.titleSmall?.copyWith(
                        color: isToday
                            ? AppColors.primary
                            : AppColors.mutedForeground,
                      ),
                    ),
                  ),
                  if (isToday) ...[
                    const SizedBox(width: 8),
                    const FlowBadge(label: 'Сегодня'),
                  ],
                ],
              ),
            ),
          ),
          for (final item in day.items)
            Padding(
              padding: const EdgeInsets.only(bottom: 8),
              child: CalendarItemCard(
                key: itemKey(item),
                item: item,
                onTap: () => onOpen(item),
              ),
            ),
        ],
      ),
    );
  }
}
