import 'package:flow_mobile/features/tasks/presentation/task_format.dart';
import 'package:flutter_test/flutter_test.dart';

import '../tasks_test_harness.dart';

void main() {
  useRussianLocale();

  group('formatScore', () {
    test('should_drop_the_zeros_and_use_a_comma', () {
      expect(formatScore(85), '85');
      expect(formatScore(100.0), '100');
      expect(formatScore(87.5), '87,5');
      expect(formatScore(84.33), '84,33');
      expect(formatScore(0), '0');
      expect(formatScore(10), '10');
      expect(formatScore(0.1), '0,1');
    });
  });

  group('parseScore', () {
    test('should_read_a_comma_a_dot_and_spaces', () {
      expect(parseScore('87,5'), 87.5);
      expect(parseScore('87.5'), 87.5);
      expect(parseScore('  85 '), 85);
      expect(parseScore('0'), 0);
    });

    test('should_return_null_when_it_is_not_a_number', () {
      expect(parseScore(''), isNull);
      expect(parseScore('abc'), isNull);
      expect(parseScore('8,5,2'), isNull);
    });
  });

  group('scoreText', () {
    test('should_show_the_maximum_when_the_task_has_one', () {
      expect(scoreText(87.5, 100), '87,5/100');
    });

    test('should_show_only_the_score_when_there_is_no_maximum', () {
      expect(scoreText(50, null), '50');
    });
  });

  group('dates', () {
    test('should_write_the_month_in_russian', () {
      expect(formatDayMonth(DateTime(2026, 12, 5)), '5 декабря');
      expect(
        formatDayMonthTime(DateTime(2026, 12, 5, 9, 30)),
        '5 декабря, 09:30',
      );
    });
  });
}
