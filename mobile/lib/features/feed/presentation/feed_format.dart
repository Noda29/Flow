import 'package:intl/intl.dart';

bool _sameDay(DateTime a, DateTime b) =>
    a.year == b.year && a.month == b.month && a.day == b.day;

/// When a post or a comment was written: `сегодня, 14:05`, `вчера, 14:05`,
/// `15 дек., 14:05` earlier this year and `15 дек. 2025, 14:05` before that.
/// Nothing when the server sent no time. [now] is for tests.
String formatPostTime(DateTime? time, {DateTime? now}) {
  if (time == null) return '';
  final today = now ?? DateTime.now();
  final clock = DateFormat.Hm().format(time);
  if (_sameDay(time, today)) return 'сегодня, $clock';
  final yesterday = DateTime(today.year, today.month, today.day - 1);
  if (_sameDay(time, yesterday)) return 'вчера, $clock';
  final date = time.year == today.year
      ? DateFormat('d MMM').format(time)
      : DateFormat('d MMM y').format(time);
  return '$date, $clock';
}

final RegExp _letterOrDigit = RegExp(r'[\p{L}\p{N}]', unicode: true);

/// Up to two capital letters for an avatar: «Тимур Асанов» → «ТА»; «?» when
/// there is nothing to take.
String initialsOf(String name) {
  final letters = <String>[];
  for (final word in name.trim().split(RegExp(r'\s+'))) {
    final letter = _letterOrDigit.firstMatch(word)?.group(0);
    if (letter != null) letters.add(letter.toUpperCase());
    if (letters.length == 2) break;
  }
  return letters.isEmpty ? '?' : letters.join();
}
