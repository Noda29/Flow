import 'package:intl/intl.dart';

/// `15 декабря`. Created on first use (after main.dart has set the `ru`
/// locale), not on every build.
final DateFormat _dayMonth = DateFormat('d MMMM');

String formatDayMonth(DateTime value) => _dayMonth.format(value);
