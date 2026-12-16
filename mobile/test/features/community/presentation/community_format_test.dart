import 'package:flow_mobile/features/community/presentation/community_format.dart';
import 'package:flutter_test/flutter_test.dart';

import '../community_test_harness.dart';

void main() {
  useRussianLocale();

  final now = DateTime(2026, 12, 15, 18, 40);

  group('formatChatTime', () {
    test('should_show_the_time_when_the_message_is_from_today', () {
      expect(formatChatTime(DateTime(2026, 12, 15, 9, 5), now: now), '09:05');
      expect(formatChatTime(DateTime(2026, 12, 15, 23, 59), now: now), '23:59');
    });

    test('should_show_the_date_when_the_message_is_from_another_day', () {
      expect(
        formatChatTime(DateTime(2026, 12, 14, 23, 59), now: now),
        '14 дек.',
      );
      expect(formatChatTime(DateTime(2025, 12, 15, 9, 5), now: now), '15 дек.');
    });

    test('should_be_empty_when_the_chat_has_no_messages', () {
      expect(formatChatTime(null, now: now), '');
    });
  });

  group('formatMessageTime', () {
    test('should_show_only_the_time_when_the_message_is_from_today', () {
      expect(
        formatMessageTime(DateTime(2026, 12, 15, 9, 5), now: now),
        '09:05',
      );
    });

    test('should_add_the_date_when_the_message_is_from_another_day', () {
      expect(
        formatMessageTime(DateTime(2026, 12, 3, 9, 5), now: now),
        '3 дек., 09:05',
      );
    });

    test('should_be_empty_when_the_time_is_unknown', () {
      expect(formatMessageTime(null, now: now), '');
    });
  });

  group('initialsOf', () {
    test('should_take_the_first_letters_of_two_words', () {
      expect(initialsOf('Тимур Асанов'), 'ТА');
      expect(initialsOf('айдар мамытов уулу'), 'АМ');
    });

    test('should_take_one_letter_of_a_group_code', () {
      expect(initialsOf('Д-23-2'), 'Д');
    });

    test('should_skip_signs_in_front_of_a_word', () {
      expect(initialsOf('#общий чат'), 'ОЧ');
      expect(initialsOf('  Тимур   '), 'Т');
    });

    test('should_take_a_digit_when_there_is_no_letter', () {
      expect(initialsOf('23'), '2');
    });

    test('should_give_a_question_mark_when_there_is_nothing_to_take', () {
      expect(initialsOf(''), '?');
      expect(initialsOf('   '), '?');
      expect(initialsOf('---'), '?');
    });
  });
}
