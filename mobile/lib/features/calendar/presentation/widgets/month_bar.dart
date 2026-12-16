import 'package:material_ui/material_ui.dart';

import '../../application/calendar_month.dart';
import '../calendar_format.dart';

/// `‹  Декабрь 2026  ›`: the month on screen and the two arrows.
class MonthBar extends StatelessWidget {
  const MonthBar({
    super.key,
    required this.month,
    required this.onPrevious,
    required this.onNext,
  });

  static const Key previousButton = Key('calendar.previous');
  static const Key nextButton = Key('calendar.next');
  static const Key titleText = Key('calendar.month');

  final CalendarMonth month;
  final VoidCallback onPrevious;
  final VoidCallback onNext;

  @override
  Widget build(BuildContext context) {
    return Padding(
      padding: const EdgeInsets.symmetric(horizontal: 8, vertical: 4),
      child: Row(
        children: [
          IconButton(
            key: previousButton,
            tooltip: 'Предыдущий месяц',
            icon: const Icon(Icons.chevron_left),
            onPressed: onPrevious,
          ),
          Expanded(
            child: Semantics(
              header: true,
              liveRegion: true,
              child: Text(
                formatMonthTitle(month),
                key: titleText,
                textAlign: TextAlign.center,
                maxLines: 1,
                overflow: TextOverflow.ellipsis,
                style: Theme.of(context).textTheme.titleMedium,
              ),
            ),
          ),
          IconButton(
            key: nextButton,
            tooltip: 'Следующий месяц',
            icon: const Icon(Icons.chevron_right),
            onPressed: onNext,
          ),
        ],
      ),
    );
  }
}
