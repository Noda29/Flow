import 'package:flutter_riverpod/flutter_riverpod.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/widgets/async_state_view.dart';
import '../application/calendar_days.dart';
import '../application/calendar_month.dart';
import '../application/calendar_providers.dart';
import '../data/models/calendar_item.dart';
import 'widgets/calendar_snack_bar.dart';
import 'widgets/day_list.dart';
import 'widgets/event_details_sheet.dart';
import 'widgets/event_form_sheet.dart';
import 'widgets/month_bar.dart';

DateTime _dateOf(DateTime moment) =>
    DateTime(moment.year, moment.month, moment.day);

/// «Календарь»: lessons, task deadlines and events of one month, day by day.
/// A tap on a row opens it in full; the student adds, changes and deletes
/// their own events.
class CalendarScreen extends StatelessWidget {
  const CalendarScreen({super.key});

  static const Key todayButton = Key('calendar.today');
  static const Key newEventButton = Key('calendar.new');

  @override
  Widget build(BuildContext context) {
    // The calendar's own messenger. The app's one shows a SnackBar in the
    // Scaffold of the tabs, over «Новое событие»: that button lives in the
    // calendar's Scaffold and makes room only for a SnackBar of its own
    // Scaffold.
    return const ScaffoldMessenger(child: _CalendarView());
  }
}

class _CalendarView extends ConsumerStatefulWidget {
  const _CalendarView();

  @override
  ConsumerState<_CalendarView> createState() => _CalendarViewState();
}

class _CalendarViewState extends ConsumerState<_CalendarView> {
  /// The day the list brings to the top, and a counter that says "do it
  /// again" when the same day is asked for twice.
  DateTime? _focusDay;
  int _focusSerial = 0;

  @override
  void initState() {
    super.initState();
    // The calendar opens on today.
    _focusDay = _today;
  }

  DateTime get _today => _dateOf(ref.read(calendarClockProvider)());

  void _focus(DateTime? day) => setState(() {
    _focusDay = day;
    _focusSerial++;
  });

  /// An arrow was tapped: the month that has today starts at today, any other
  /// month at its first day.
  void _showMonth(CalendarMonth month) {
    ref.read(visibleMonthProvider.notifier).show(month);
    _focus(month.contains(_today) ? _today : null);
  }

  void _goToToday() {
    final today = _today;
    ref.read(visibleMonthProvider.notifier).show(CalendarMonth.of(today));
    _focus(today);
  }

  Future<void> _refresh(CalendarMonth month) async {
    final messenger = ScaffoldMessenger.of(context);
    try {
      ref.invalidate(calendarMonthProvider(month));
      await ref.read(calendarMonthProvider(month).future);
    } catch (error) {
      showCalendarMessage(
        messenger,
        ApiException.messageOf(
          error,
          fallback: 'Не удалось обновить календарь',
        ),
      );
    }
  }

  /// Shows the month of [moment] and brings its day to the top once the
  /// month has been read again (an event that was just saved is in it).
  Future<void> _reveal(DateTime moment) async {
    final month = CalendarMonth.of(moment);
    ref.read(visibleMonthProvider.notifier).show(month);
    try {
      await ref.read(calendarMonthProvider(month).future);
    } catch (_) {
      // The list shows the error itself, with «Повторить».
    }
    if (!mounted) return;
    _focus(_dateOf(moment));
  }

  Future<void> _createEvent() async {
    final month = ref.read(visibleMonthProvider);
    final now = ref.read(calendarClockProvider)();
    // A new event starts at the next full hour; in a month other than this
    // one, at nine in the morning of its first day.
    final start = month.contains(now)
        ? DateTime(now.year, now.month, now.day, now.hour + 1)
        : DateTime(month.year, month.month, 1, 9);
    final messenger = ScaffoldMessenger.of(context);
    final saved = await showEventFormSheet(context, initialStart: start);
    if (saved == null || !mounted) return;
    showCalendarMessage(messenger, 'Событие добавлено');
    await _reveal(saved);
  }

  Future<void> _open(CalendarItem item) async {
    final messenger = ScaffoldMessenger.of(context);
    final result = await showEventDetailsSheet(context, item);
    if (!mounted) return;
    switch (result) {
      case EventDetailsResult.deleted:
        showCalendarMessage(messenger, 'Событие удалено');
      case EventDetailsResult.edit:
        await _edit(item, messenger);
      case null:
        break;
    }
  }

  Future<void> _edit(
    CalendarItem item,
    ScaffoldMessengerState messenger,
  ) async {
    final start = item.startsAt ?? ref.read(calendarClockProvider)();
    final saved = await showEventFormSheet(
      context,
      initialStart: start,
      editing: item,
    );
    if (saved == null || !mounted) return;
    showCalendarMessage(messenger, 'Изменения сохранены');
    await _reveal(saved);
  }

  @override
  Widget build(BuildContext context) {
    final month = ref.watch(visibleMonthProvider);
    final days = ref.watch(calendarMonthProvider(month));
    final focusDay = _focusDay;

    return Scaffold(
      appBar: AppBar(
        title: const Text('Календарь'),
        actions: [
          TextButton(
            key: CalendarScreen.todayButton,
            onPressed: _goToToday,
            child: const Text('Сегодня'),
          ),
          const SizedBox(width: 8),
        ],
      ),
      floatingActionButton: FloatingActionButton.extended(
        key: CalendarScreen.newEventButton,
        tooltip: 'Новое событие',
        onPressed: _createEvent,
        icon: const Icon(Icons.add),
        label: const Text('Новое событие'),
      ),
      body: Column(
        children: [
          MonthBar(
            month: month,
            onPrevious: () => _showMonth(month.previous),
            onNext: () => _showMonth(month.next),
          ),
          Expanded(
            child: AsyncStateView<List<CalendarDay>>(
              value: days,
              isEmpty: (days) => days.isEmpty,
              emptyTitle: 'В этом месяце событий нет',
              emptyMessage: 'Добавьте событие или выберите другой месяц.',
              emptyIcon: Icons.event_busy_outlined,
              onRetry: () => ref.invalidate(calendarMonthProvider(month)),
              data: (days) => DayList(
                days: days,
                today: _today,
                focusDay: focusDay != null && month.contains(focusDay)
                    ? focusDay
                    : null,
                focusSerial: _focusSerial,
                onOpen: _open,
                onRefresh: () => _refresh(month),
              ),
            ),
          ),
        ],
      ),
    );
  }
}
