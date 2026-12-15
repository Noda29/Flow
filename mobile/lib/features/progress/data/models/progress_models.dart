import 'dart:math' as math;

/// Safe progress numbers for widgets (web `progressSummary`).
/// The mock-up showed «17 из 5»: negative or missing values become 0, done is
/// capped by total and percent (0..100) is recomputed from done / total.
class ProgressSummary {
  const ProgressSummary._(this.done, this.total, this.percent);

  factory ProgressSummary.of({required int done, required int total}) {
    final safeTotal = math.max(0, total);
    final safeDone = done.clamp(0, safeTotal);
    final percent = safeTotal == 0 ? 0 : (safeDone * 100 / safeTotal).round();
    return ProgressSummary._(safeDone, safeTotal, percent);
  }

  final int done;
  final int total;
  final int percent;
}

/// A backend percent (may be null or out of range) clamped to 0..100;
/// null stays null: «nothing is scored yet» is not the same as 0 %.
int? clampPercent(num? value) {
  if (value == null || value.isNaN) return null;
  return value.clamp(0, 100).round();
}

DateTime? _parseDate(Object? value) =>
    value is String ? DateTime.tryParse(value) : null;

int _int(Object? value) => (value as num?)?.toInt() ?? 0;

String _isoDate(DateTime d) =>
    '${d.year.toString().padLeft(4, '0')}-'
    '${d.month.toString().padLeft(2, '0')}-'
    '${d.day.toString().padLeft(2, '0')}';

/// `MonthProgressResponse` of `GET /api/progress/month`: of the tasks due in
/// [month] (`yyyy-MM`), how many are done.
class MonthProgress {
  const MonthProgress({
    required this.month,
    required this.done,
    required this.total,
    required this.percent,
  });

  /// `2026-12`.
  final String month;
  final int done;
  final int total;
  final int percent;

  /// Sanitized numbers for the ring (never «17 из 5»).
  ProgressSummary get summary => ProgressSummary.of(done: done, total: total);

  /// First day of [month] in local time, or null if it cannot be parsed.
  DateTime? get monthStart {
    final parts = month.split('-');
    if (parts.length != 2) return null;
    final year = int.tryParse(parts[0]);
    final m = int.tryParse(parts[1]);
    if (year == null || m == null || m < 1 || m > 12) return null;
    return DateTime(year, m);
  }

  factory MonthProgress.fromJson(Map<String, dynamic> json) => MonthProgress(
    month: json['month'] as String? ?? '',
    done: _int(json['done']),
    total: _int(json['total']),
    percent: _int(json['percent']),
  );

  Map<String, dynamic> toJson() => {
    'month': month,
    'done': done,
    'total': total,
    'percent': percent,
  };
}

/// `DayLoadResponse`: deadlines due on one day.
class DayLoad {
  const DayLoad({required this.day, required this.due});

  /// Local date (the server sends `LocalDate` without a time zone).
  final DateTime? day;
  final int due;

  factory DayLoad.fromJson(Map<String, dynamic> json) =>
      DayLoad(day: _parseDate(json['day']), due: _int(json['due']));

  Map<String, dynamic> toJson() => {
    'day': day == null ? null : _isoDate(day!),
    'due': due,
  };
}

/// `WeekLoadResponse` of `GET /api/progress/week`: deadlines per day, Mon..Sun.
class WeekLoad {
  const WeekLoad({
    required this.weekStart,
    required this.total,
    required this.days,
  });

  final DateTime? weekStart;
  final int total;
  final List<DayLoad> days;

  /// Days that have a date, with negative counts shown as 0.
  List<DayLoad> get chartDays => [
    for (final d in days)
      if (d.day != null) DayLoad(day: d.day, due: math.max(0, d.due)),
  ];

  factory WeekLoad.fromJson(Map<String, dynamic> json) {
    final rawDays = json['days'];
    return WeekLoad(
      weekStart: _parseDate(json['weekStart']),
      total: _int(json['total']),
      days: rawDays is List
          ? rawDays
                .whereType<Map<String, dynamic>>()
                .map(DayLoad.fromJson)
                .toList(growable: false)
          : const [],
    );
  }

  Map<String, dynamic> toJson() => {
    'weekStart': weekStart == null ? null : _isoDate(weekStart!),
    'total': total,
    'days': [for (final d in days) d.toJson()],
  };
}

/// `WeekTrendResponse` of `GET /api/progress/trend`: one week of the trend.
class WeekTrend {
  const WeekTrend({
    required this.weekStart,
    required this.due,
    required this.onTime,
    required this.cumulativeOnTime,
    this.changeFromPrevious,
  });

  final DateTime? weekStart;

  /// Tasks due that week.
  final int due;

  /// How many of them were accepted on time.
  final int onTime;

  /// Running total of on-time work up to this week.
  final int cumulativeOnTime;

  /// Change of [onTime] against the previous week; null for the first week.
  final int? changeFromPrevious;

  /// [due] without negative values.
  int get safeDue => math.max(0, due);

  /// [onTime] never drawn above [due] (same «17 из 5» protection as the ring).
  int get safeOnTime => onTime.clamp(0, safeDue);

  factory WeekTrend.fromJson(Map<String, dynamic> json) => WeekTrend(
    weekStart: _parseDate(json['weekStart']),
    due: _int(json['due']),
    onTime: _int(json['onTime']),
    cumulativeOnTime: _int(json['cumulativeOnTime']),
    changeFromPrevious: (json['changeFromPrevious'] as num?)?.toInt(),
  );

  Map<String, dynamic> toJson() => {
    'weekStart': weekStart == null ? null : _isoDate(weekStart!),
    'due': due,
    'onTime': onTime,
    'cumulativeOnTime': cumulativeOnTime,
    'changeFromPrevious': changeFromPrevious,
  };
}

/// `CourseProgressResponse` of `GET /api/progress/courses`: one course of the
/// student's group next to the group average. Percents are null while
/// nothing is scored.
class CourseProgress {
  const CourseProgress({
    required this.courseId,
    required this.subjectName,
    required this.total,
    required this.done,
    this.myScorePercent,
    this.groupScorePercent,
  });

  final int courseId;
  final String subjectName;
  final int total;
  final int done;
  final double? myScorePercent;
  final double? groupScorePercent;

  ProgressSummary get tasks => ProgressSummary.of(done: done, total: total);

  int? get myPercent => clampPercent(myScorePercent);

  int? get groupPercent => clampPercent(groupScorePercent);

  factory CourseProgress.fromJson(Map<String, dynamic> json) => CourseProgress(
    courseId: _int(json['courseId']),
    subjectName: json['subjectName'] as String? ?? '',
    total: _int(json['total']),
    done: _int(json['done']),
    myScorePercent: (json['myScorePercent'] as num?)?.toDouble(),
    groupScorePercent: (json['groupScorePercent'] as num?)?.toDouble(),
  );

  Map<String, dynamic> toJson() => {
    'courseId': courseId,
    'subjectName': subjectName,
    'total': total,
    'done': done,
    'myScorePercent': myScorePercent,
    'groupScorePercent': groupScorePercent,
  };
}
