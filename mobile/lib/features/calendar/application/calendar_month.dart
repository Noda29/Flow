/// A month of the calendar: what the screen loads at a time (the server takes
/// up to 62 days, a month is at most 31). Equal months are equal values, so
/// it can key a provider family.
class CalendarMonth {
  const CalendarMonth._(this.year, this.month);

  /// The month that has [day] in it.
  factory CalendarMonth.of(DateTime day) =>
      CalendarMonth._(day.year, day.month);

  final int year;

  /// 1 = January … 12 = December.
  final int month;

  /// Its first day (local midnight).
  DateTime get first => DateTime(year, month);

  /// Its last day (local midnight).
  DateTime get last => DateTime(year, month + 1, 0);

  CalendarMonth get next => CalendarMonth.of(DateTime(year, month + 1));

  CalendarMonth get previous => CalendarMonth.of(DateTime(year, month - 1));

  bool contains(DateTime day) => day.year == year && day.month == month;

  @override
  bool operator ==(Object other) =>
      other is CalendarMonth && other.year == year && other.month == month;

  @override
  int get hashCode => Object.hash(year, month);

  @override
  String toString() => '$year-${month.toString().padLeft(2, '0')}';
}
