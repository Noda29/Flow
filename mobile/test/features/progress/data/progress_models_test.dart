import 'package:flow_mobile/core/theme/app_colors.dart';
import 'package:flow_mobile/features/progress/data/models/progress_models.dart';
import 'package:flow_mobile/features/progress/presentation/widgets/progress_charts.dart';
import 'package:flutter_test/flutter_test.dart';

void main() {
  group('ProgressSummary', () {
    test('should_cap_done_by_total_when_server_sends_17_of_5', () {
      final s = ProgressSummary.of(done: 17, total: 5);

      expect((s.done, s.total, s.percent), (5, 5, 100));
    });

    test('should_be_zero_when_total_is_zero_or_negative', () {
      expect(ProgressSummary.of(done: 3, total: 0).percent, 0);
      final negative = ProgressSummary.of(done: -2, total: -1);
      expect((negative.done, negative.total, negative.percent), (0, 0, 0));
    });

    test('should_round_percent_when_division_is_not_exact', () {
      expect(ProgressSummary.of(done: 2, total: 3).percent, 67);
    });
  });

  test('should_clamp_percent_and_keep_null_when_nothing_is_scored', () {
    expect(clampPercent(null), isNull);
    expect(clampPercent(120.4), 100);
    expect(clampPercent(-3), 0);
    expect(clampPercent(84.6), 85);
  });

  test('should_parse_month_progress_when_json_is_complete', () {
    final m = MonthProgress.fromJson({
      'month': '2026-12',
      'done': 3,
      'total': 4,
      'percent': 75,
    });

    expect(m.month, '2026-12');
    expect(m.monthStart, DateTime(2026, 12));
    expect(m.summary.percent, 75);
    expect(MonthProgress.fromJson(m.toJson()).total, 4);
    expect(MonthProgress.fromJson(const {}).monthStart, isNull);
  });

  test('should_parse_week_load_and_skip_days_without_date', () {
    final w = WeekLoad.fromJson({
      'weekStart': '2026-12-14',
      'total': 3,
      'days': [
        {'day': '2026-12-14', 'due': 2},
        {'day': '2026-12-15', 'due': -1},
        {'due': 5},
      ],
    });

    expect(w.weekStart, DateTime(2026, 12, 14));
    expect(w.total, 3);
    expect(w.days, hasLength(3));
    expect(w.chartDays.map((d) => d.due), [2, 0]);
    expect(w.toJson()['days'], [
      {'day': '2026-12-14', 'due': 2},
      {'day': '2026-12-15', 'due': -1},
      {'day': null, 'due': 5},
    ]);
  });

  test('should_parse_week_trend_and_never_show_on_time_above_due', () {
    final t = WeekTrend.fromJson({
      'weekStart': '2026-12-07',
      'due': 2,
      'onTime': 5,
      'cumulativeOnTime': 9,
      'changeFromPrevious': -1,
    });

    expect(t.weekStart, DateTime(2026, 12, 7));
    expect(t.safeOnTime, 2);
    expect(t.cumulativeOnTime, 9);
    expect(t.changeFromPrevious, -1);
    expect(WeekTrend.fromJson({'due': 1}).changeFromPrevious, isNull);
  });

  test('should_parse_course_progress_with_null_scores', () {
    final c = CourseProgress.fromJson({
      'courseId': 4,
      'subjectName': 'Базы данных',
      'total': 6,
      'done': 2,
      'myScorePercent': 91.25,
      'groupScorePercent': null,
    });

    expect(c.courseId, 4);
    expect(c.subjectName, 'Базы данных');
    expect(c.tasks.percent, 33);
    expect(c.myPercent, 91);
    expect(c.groupPercent, isNull);
    expect(c.toJson()['myScorePercent'], 91.25);
  });

  group('charts', () {
    test('should_keep_axis_nonzero_when_all_values_are_zero', () {
      expect(niceAxisMax(0), 4);
      expect(niceAxisMax(4), 4);
      expect(niceAxisMax(5), 8);
      expect(niceAxisMax(13), 16);
    });

    test('should_draw_single_soft_section_when_nothing_is_due', () {
      final sections = MonthRing.sections(
        ProgressSummary.of(done: 0, total: 0),
      );

      expect(sections, hasLength(1));
      expect(sections.single.color, AppColors.primarySoft);
    });

    test('should_skip_zero_sections_when_everything_is_done', () {
      final sections = MonthRing.sections(
        ProgressSummary.of(done: 4, total: 4),
      );

      expect(sections.single.value, 4);
      expect(sections.single.color, AppColors.primary);
    });
  });
}
