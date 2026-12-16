import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_exception.dart';
import '../data/calendar_api.dart';
import '../data/models/event_input.dart';
import 'calendar_days.dart';
import 'calendar_month.dart';

/// No automatic retry: the screen shows ErrorView with «Повторить» at once
/// (and pull-to-refresh does not hang while Riverpod retries in background).
Duration? _noRetry(int retryCount, Object error) => null;

/// "Now" of the calendar: the day marked as today, the month the screen opens
/// on and the time a new event starts at. Tests put a fixed time here.
final calendarClockProvider = Provider<DateTime Function()>(
  (ref) => DateTime.now,
);

/// Which month is shown. Lives as long as the screen is open; it opens on the
/// month that has today in it.
class VisibleMonthNotifier extends Notifier<CalendarMonth> {
  @override
  CalendarMonth build() => CalendarMonth.of(ref.read(calendarClockProvider)());

  void show(CalendarMonth month) => state = month;

  void next() => state = state.next;

  void previous() => state = state.previous;
}

final visibleMonthProvider =
    NotifierProvider.autoDispose<VisibleMonthNotifier, CalendarMonth>(
      VisibleMonthNotifier.new,
    );

/// Everything on in one month: lessons, task deadlines and events, the days
/// in order (days with nothing on are left out).
class CalendarMonthNotifier extends AsyncNotifier<List<CalendarDay>> {
  CalendarMonthNotifier(this.month);

  final CalendarMonth month;

  @override
  Future<List<CalendarDay>> build() async => groupByDay(
    await ref
        .watch(calendarApiProvider)
        .items(from: month.first, to: month.last),
  );
}

final calendarMonthProvider = AsyncNotifierProvider.autoDispose
    .family<CalendarMonthNotifier, List<CalendarDay>, CalendarMonth>(
      CalendarMonthNotifier.new,
      retry: _noRetry,
    );

/// Commands on the student's own events. Each one makes the calendar read the
/// month again.
class CalendarActions {
  const CalendarActions(this._ref);

  final Ref _ref;

  /// Creates a personal event. Throws [ApiException] for the form to show.
  Future<void> create(EventInput event) async {
    await _ref.read(calendarApiProvider).createPersonalEvent(event);
    _ref.invalidate(calendarMonthProvider);
  }

  /// Saves the changes of an event. When the event is gone (it was deleted
  /// elsewhere) the calendar forgets it before the error goes on.
  Future<void> update(int eventId, EventInput event) async {
    try {
      await _ref.read(calendarApiProvider).updateEvent(eventId, event);
    } on ApiException catch (error) {
      if (error.isNotFound) _ref.invalidate(calendarMonthProvider);
      rethrow;
    }
    _ref.invalidate(calendarMonthProvider);
  }

  /// Deletes an event. An event that is gone already is what the student
  /// wanted, so 404 is not an error.
  Future<void> delete(int eventId) async {
    try {
      await _ref.read(calendarApiProvider).deleteEvent(eventId);
    } on ApiException catch (error) {
      if (!error.isNotFound) rethrow;
    }
    _ref.invalidate(calendarMonthProvider);
  }
}

final calendarActionsProvider = Provider<CalendarActions>(CalendarActions.new);
