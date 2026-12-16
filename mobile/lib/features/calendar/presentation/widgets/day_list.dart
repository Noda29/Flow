import 'package:material_ui/material_ui.dart';

import '../../application/calendar_days.dart';
import '../../data/models/calendar_item.dart';
import 'day_section.dart';

/// The days of a month one under another, with pull-to-refresh.
///
/// Brings [focusDay] to the top when the list first shows and whenever
/// [focusSerial] changes: that day, or the next one that has something on, or
/// the last day when nothing is later. A month holds at most a few hundred
/// rows, so all of them are built, which is what lets a day be found by its
/// key.
class DayList extends StatefulWidget {
  const DayList({
    super.key,
    required this.days,
    required this.today,
    required this.onOpen,
    required this.onRefresh,
    this.focusDay,
    this.focusSerial = 0,
  });

  final List<CalendarDay> days;
  final DateTime today;
  final void Function(CalendarItem item) onOpen;
  final Future<void> Function() onRefresh;
  final DateTime? focusDay;
  final int focusSerial;

  @override
  State<DayList> createState() => _DayListState();
}

class _DayListState extends State<DayList> {
  static const Duration _scrollTime = Duration(milliseconds: 300);

  final Map<DateTime, GlobalKey> _keys = {};

  @override
  void initState() {
    super.initState();
    _focus(animate: false);
  }

  @override
  void didUpdateWidget(DayList oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (widget.focusSerial != oldWidget.focusSerial) _focus(animate: true);
  }

  void _focus({required bool animate}) {
    if (widget.focusDay == null) return;
    // After the frame: the sections must have been laid out to be found.
    WidgetsBinding.instance.addPostFrameCallback((_) {
      final target = widget.focusDay;
      final days = widget.days;
      if (!mounted || target == null || days.isEmpty) return;
      final day = days.firstWhere(
        (day) => !day.date.isBefore(target),
        orElse: () => days.last,
      );
      final context = _keys[day.date]?.currentContext;
      if (context == null) return;
      Scrollable.ensureVisible(
        context,
        duration: animate ? _scrollTime : Duration.zero,
        curve: Curves.easeOut,
      );
    });
  }

  bool _isToday(DateTime date) =>
      date.year == widget.today.year &&
      date.month == widget.today.month &&
      date.day == widget.today.day;

  @override
  Widget build(BuildContext context) {
    final shown = {for (final day in widget.days) day.date};
    _keys.removeWhere((date, _) => !shown.contains(date));
    return RefreshIndicator(
      onRefresh: widget.onRefresh,
      child: SingleChildScrollView(
        physics: const AlwaysScrollableScrollPhysics(),
        // The bottom space keeps the last row clear of the button.
        padding: const EdgeInsets.fromLTRB(16, 0, 16, 96),
        child: Column(
          crossAxisAlignment: CrossAxisAlignment.stretch,
          children: [
            for (final day in widget.days)
              DaySection(
                key: _keys.putIfAbsent(day.date, () => GlobalKey()),
                day: day,
                isToday: _isToday(day.date),
                onOpen: widget.onOpen,
              ),
          ],
        ),
      ),
    );
  }
}
