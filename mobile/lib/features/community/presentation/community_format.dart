import 'package:intl/intl.dart';

bool _sameDay(DateTime a, DateTime b) =>
    a.year == b.year && a.month == b.month && a.day == b.day;

/// When the newest message of a chat was written, for the list: `14:05` for
/// today, `15 дек.` for an earlier day, nothing for a chat without messages.
/// [now] is for tests.
String formatChatTime(DateTime? time, {DateTime? now}) {
  if (time == null) return '';
  return _sameDay(time, now ?? DateTime.now())
      ? DateFormat.Hm().format(time)
      : DateFormat('d MMM').format(time);
}

/// The time under a message: `14:05` for today, `15 дек., 14:05` before.
String formatMessageTime(DateTime? time, {DateTime? now}) {
  if (time == null) return '';
  return _sameDay(time, now ?? DateTime.now())
      ? DateFormat.Hm().format(time)
      : DateFormat('d MMM, HH:mm').format(time);
}

final RegExp _letterOrDigit = RegExp(r'[\p{L}\p{N}]', unicode: true);

/// Up to two capital letters for an avatar: «Тимур Асанов» → «ТА»,
/// «Д-23-2» → «Д»; «?» when there is nothing to take.
String initialsOf(String title) {
  final letters = <String>[];
  for (final word in title.trim().split(RegExp(r'\s+'))) {
    final letter = _letterOrDigit.firstMatch(word)?.group(0);
    if (letter != null) letters.add(letter.toUpperCase());
    if (letters.length == 2) break;
  }
  return letters.isEmpty ? '?' : letters.join();
}
