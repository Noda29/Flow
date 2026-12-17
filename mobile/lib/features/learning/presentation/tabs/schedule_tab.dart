import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:intl/intl.dart';
import 'package:material_ui/material_ui.dart';

import '../../../../core/widgets/async_state_view.dart';
import '../../../../core/widgets/flow_button.dart';
import '../../application/learning_providers.dart';
import '../../data/models/learning_models.dart';
import '../widgets/learning_widgets.dart';

/// «Расписание»: День / Неделя and ‹ date › navigation (`GET /api/schedule`).
class ScheduleTab extends ConsumerStatefulWidget {
  const ScheduleTab({super.key, this.today});

  /// Fixed «today» for tests; null means the device clock.
  final DateTime? today;

  static const Key dayButton = Key('learning.schedule.day');
  static const Key weekButton = Key('learning.schedule.week');
  static const Key previousButton = Key('learning.schedule.previous');
  static const Key nextButton = Key('learning.schedule.next');

  @override
  ConsumerState<ScheduleTab> createState() => _ScheduleTabState();
}

class _ScheduleTabState extends ConsumerState<ScheduleTab> {
  late final DateTime _today = _dayOf(widget.today ?? DateTime.now());
  late DateTime _date = _today;
  SchedulePeriod _period = SchedulePeriod.day;

  static DateTime _dayOf(DateTime d) => DateTime(d.year, d.month, d.day);

  void _move(int direction) => setState(
    () => _date = DateTime(
      _date.year,
      _date.month,
      _date.day + direction * _period.step,
    ),
  );

  String get _title {
    if (_period == SchedulePeriod.week) return 'Расписание на неделю';
    return _date == _today ? 'Расписание на сегодня' : 'Расписание';
  }

  String get _dateLabel {
    if (_period == SchedulePeriod.day) {
      return DateFormat('EEE, d MMMM', 'ru').format(_date);
    }
    // Monday..Sunday of the week that holds _date, as the server counts it.
    final monday = _date.subtract(Duration(days: _date.weekday - 1));
    final sunday = DateTime(monday.year, monday.month, monday.day + 6);
    return '${DateFormat('d MMM', 'ru').format(monday)} – '
        '${DateFormat('d MMM', 'ru').format(sunday)}';
  }

  @override
  Widget build(BuildContext context) {
    final query = (date: _date, period: _period);
    final value = ref.watch(scheduleProvider(query));
    final text = Theme.of(context).textTheme;

    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      children: [
        Padding(
          padding: const EdgeInsets.fromLTRB(16, 12, 16, 4),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.start,
            children: [
              Text(_title, style: text.titleLarge),
              const SizedBox(height: 8),
              Row(
                children: [
                  _PeriodButton(
                    key: ScheduleTab.dayButton,
                    label: 'День',
                    selected: _period == SchedulePeriod.day,
                    onPressed: () =>
                        setState(() => _period = SchedulePeriod.day),
                  ),
                  const SizedBox(width: 8),
                  _PeriodButton(
                    key: ScheduleTab.weekButton,
                    label: 'Неделя',
                    selected: _period == SchedulePeriod.week,
                    onPressed: () =>
                        setState(() => _period = SchedulePeriod.week),
                  ),
                ],
              ),
              Row(
                children: [
                  IconButton(
                    key: ScheduleTab.previousButton,
                    tooltip: 'Назад',
                    onPressed: () => _move(-1),
                    icon: const Icon(Icons.chevron_left),
                  ),
                  Expanded(
                    child: Text(
                      _dateLabel,
                      textAlign: TextAlign.center,
                      style: text.titleSmall,
                      maxLines: 1,
                      overflow: TextOverflow.ellipsis,
                    ),
                  ),
                  IconButton(
                    key: ScheduleTab.nextButton,
                    tooltip: 'Вперёд',
                    onPressed: () => _move(1),
                    icon: const Icon(Icons.chevron_right),
                  ),
                ],
              ),
            ],
          ),
        ),
        Expanded(
          child: AsyncStateView<Schedule>(
            value: value,
            isEmpty: (s) => s.lessons.isEmpty,
            emptyTitle: 'Занятий нет',
            emptyMessage: _period == SchedulePeriod.day
                ? 'В этот день пар нет.'
                : 'На этой неделе пар нет.',
            emptyIcon: Icons.event_busy_outlined,
            onRetry: () => ref.invalidate(scheduleProvider(query)),
            data: (s) => RefreshIndicator(
              onRefresh: () async {
                ref.invalidate(scheduleProvider(query));
                try {
                  await ref.read(scheduleProvider(query).future);
                } catch (_) {
                  // AsyncStateView shows the error.
                }
              },
              child: ListView.separated(
                physics: const AlwaysScrollableScrollPhysics(),
                padding: const EdgeInsets.fromLTRB(16, 4, 16, 24),
                itemCount: s.lessons.length,
                separatorBuilder: (_, _) => const SizedBox(height: 8),
                itemBuilder: (_, i) => LessonTile(
                  lesson: s.lessons[i],
                  showDate: _period == SchedulePeriod.week,
                ),
              ),
            ),
          ),
        ),
      ],
    );
  }
}

class _PeriodButton extends StatelessWidget {
  const _PeriodButton({
    super.key,
    required this.label,
    required this.selected,
    required this.onPressed,
  });

  final String label;
  final bool selected;
  final VoidCallback onPressed;

  @override
  Widget build(BuildContext context) => Semantics(
    selected: selected,
    child: FlowButton(
      label: label,
      size: FlowButtonSize.sm,
      variant: selected ? FlowButtonVariant.primary : FlowButtonVariant.outline,
      onPressed: onPressed,
    ),
  );
}
