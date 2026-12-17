import 'package:flow_mobile/features/feed/presentation/feed_format.dart';
import 'package:flutter_test/flutter_test.dart';

import '../feed_test_harness.dart';

void main() {
  useRussianLocale();

  group('formatPostTime', () {
    final now = DateTime(2026, 12, 16, 15, 30);

    test('should_say_today_with_the_time', () {
      expect(
        formatPostTime(DateTime(2026, 12, 16, 9, 5), now: now),
        'сегодня, 09:05',
      );
    });

    test('should_say_yesterday_with_the_time', () {
      expect(
        formatPostTime(DateTime(2026, 12, 15, 23, 59), now: now),
        'вчера, 23:59',
      );
    });

    test('should_say_yesterday_across_the_start_of_a_month', () {
      final firstOfMonth = DateTime(2027, 1, 1, 8);

      expect(
        formatPostTime(DateTime(2026, 12, 31, 20, 15), now: firstOfMonth),
        'вчера, 20:15',
      );
    });

    test('should_say_the_date_for_an_earlier_day_of_this_year', () {
      expect(
        formatPostTime(DateTime(2026, 12, 3, 14, 5), now: now),
        '3 дек., 14:05',
      );
    });

    test('should_add_the_year_for_an_earlier_year', () {
      expect(
        formatPostTime(DateTime(2025, 5, 20, 8, 0), now: now),
        '20 мая 2025, 08:00',
      );
    });

    test('should_say_nothing_when_the_time_is_unknown', () {
      expect(formatPostTime(null), '');
    });
  });

  group('initialsOf', () {
    test('should_take_the_first_letters_of_two_words', () {
      expect(initialsOf('Тимур Асанов'), 'ТА');
    });

    test('should_take_one_letter_of_one_word', () {
      expect(initialsOf('айдар'), 'А');
    });

    test('should_take_only_two_of_three_words', () {
      expect(initialsOf('Айгерим Жумабекова Иванова'), 'АЖ');
    });

    test('should_skip_signs_and_use_digits', () {
      expect(initialsOf('«Д-23-2» чат'), 'ДЧ');
      expect(initialsOf('23 группа'), '2Г');
    });

    test('should_give_a_question_mark_when_there_is_nothing_to_take', () {
      expect(initialsOf('   '), '?');
      expect(initialsOf('---'), '?');
    });
  });
}
