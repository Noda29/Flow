import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import 'models/gpa_models.dart';
import 'models/progress_models.dart';

/// «Прогресс» endpoints of the current student.
/// Contract: frontend/src/api/generated/progress/progress.ts and backend
/// `app.flow.analytics.api.ProgressController`.
class ProgressApi {
  const ProgressApi(this._client);

  final ApiClient _client;

  /// Weeks of the trend the web page asks for (server allows 1..26).
  static const int trendWeeks = 8;

  /// `GET /api/progress/month`: done of due in the current month.
  Future<MonthProgress> month() async =>
      MonthProgress.fromJson(_map(await _client.get('/api/progress/month')));

  /// `GET /api/progress/week`: deadlines per day of the current week.
  Future<WeekLoad> week() async =>
      WeekLoad.fromJson(_map(await _client.get('/api/progress/week')));

  /// `GET /api/progress/trend?weeks=N`: on-time work per week, oldest first.
  Future<List<WeekTrend>> trend({int weeks = trendWeeks}) async => _list(
    await _client.get('/api/progress/trend', query: {'weeks': weeks}),
    WeekTrend.fromJson,
  );

  /// `GET /api/progress/courses`: progress and scores per course.
  Future<List<CourseProgress>> courses() async => _list(
    await _client.get('/api/progress/courses'),
    CourseProgress.fromJson,
  );

  /// `GET /api/grades/my/gpa`: GPA on the 4.0 scale (`gpa` is null until the
  /// first graded work).
  Future<GpaSummary> myGpa() async =>
      GpaSummary.fromJson(_map(await _client.get('/api/grades/my/gpa')));

  static Map<String, dynamic> _map(Object? json) {
    if (json is Map<String, dynamic>) return json;
    throw const ApiException(message: 'Некорректный ответ сервера');
  }

  static List<T> _list<T>(
    Object? json,
    T Function(Map<String, dynamic> item) fromJson,
  ) {
    if (json is! List) {
      throw const ApiException(message: 'Некорректный ответ сервера');
    }
    return json
        .whereType<Map<String, dynamic>>()
        .map(fromJson)
        .toList(growable: false);
  }
}

final progressApiProvider = Provider<ProgressApi>(
  (ref) => ProgressApi(ref.watch(apiClientProvider)),
);
