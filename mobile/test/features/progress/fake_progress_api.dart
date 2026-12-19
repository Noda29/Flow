import 'dart:async';

import 'package:flow_mobile/features/progress/data/models/gpa_models.dart';
import 'package:flow_mobile/features/progress/data/models/progress_models.dart';
import 'package:flow_mobile/features/progress/data/progress_api.dart';

/// ProgressApi without HTTP. Each `*Result` is a value, an error to throw,
/// or a [Completer] whose future is returned (to keep the card loading).
class FakeProgressApi implements ProgressApi {
  Object monthResult = const MonthProgress(
    month: '2026-12',
    done: 0,
    total: 0,
    percent: 0,
  );
  Object weekResult = WeekLoad(
    weekStart: DateTime(2026, 12, 14),
    total: 0,
    days: [
      for (var i = 0; i < 7; i++)
        DayLoad(day: DateTime(2026, 12, 14 + i), due: 0),
    ],
  );
  Object trendResult = const <WeekTrend>[];
  Object coursesResult = const <CourseProgress>[];
  Object gpaResult = const GpaSummary();

  int monthCalls = 0;
  int coursesCalls = 0;

  Future<T> _answer<T>(Object result) {
    if (result is Completer<T>) return result.future;
    if (result is T) return Future<T>.value(result as T);
    return Future<T>.error(result);
  }

  @override
  Future<MonthProgress> month() {
    monthCalls++;
    return _answer(monthResult);
  }

  @override
  Future<WeekLoad> week() => _answer(weekResult);

  @override
  Future<List<WeekTrend>> trend({int weeks = ProgressApi.trendWeeks}) =>
      _answer(trendResult);

  @override
  Future<List<CourseProgress>> courses() {
    coursesCalls++;
    return _answer(coursesResult);
  }

  @override
  Future<GpaSummary> myGpa() => _answer(gpaResult);
}
