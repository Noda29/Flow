import '../data/models/calendar_item.dart';

/// The rows of one day, in the order they happen.
class CalendarDay {
  const CalendarDay(this.date, this.items);

  /// Local midnight of the day.
  final DateTime date;
  final List<CalendarItem> items;
}

/// [items] grouped by the local day they start on: the days in order, and
/// the rows of a day by their start (rows that start together stay in the
/// order the server sent them). A row without a start cannot be placed and
/// is left out, like on the web page. A row that lasts several days stands
/// on the day it starts.
List<CalendarDay> groupByDay(Iterable<CalendarItem> items) {
  final placed = <({int index, DateTime start, CalendarItem item})>[];
  var index = 0;
  for (final item in items) {
    final start = item.startsAt;
    if (start != null) placed.add((index: index, start: start, item: item));
    index++;
  }
  // `List.sort` is not stable: the original place breaks the ties.
  placed.sort((a, b) {
    final byStart = a.start.compareTo(b.start);
    return byStart != 0 ? byStart : a.index.compareTo(b.index);
  });
  final byDate = <DateTime, List<CalendarItem>>{};
  for (final entry in placed) {
    final start = entry.start;
    byDate
        .putIfAbsent(DateTime(start.year, start.month, start.day), () => [])
        .add(entry.item);
  }
  return [
    for (final day in byDate.entries)
      CalendarDay(day.key, List.unmodifiable(day.value)),
  ];
}
