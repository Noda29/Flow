import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import 'models/attendance_models.dart';
import 'models/learning_models.dart';

/// Requests of «Обучение». Contract: frontend/src/api/generated/
/// `schedule/`, `grades/`, `course-materials/`, `attendance/` and `payments/`.
class LearningApi {
  const LearningApi(this._client);

  final ApiClient _client;

  /// Size of the first page of the payment journal (as on the web).
  static const int paymentsPageSize = 20;

  /// `GET /api/schedule?date=yyyy-MM-dd&period=DAY|WEEK`: the user's own
  /// lessons (group of a student, courses of a teacher).
  Future<Schedule> schedule(DateTime date, SchedulePeriod period) async =>
      Schedule.fromJson(
        _map(
          await _client.get(
            '/api/schedule',
            query: {'date': isoDate(date), 'period': period.code},
          ),
        ),
      );

  /// `GET /api/courses/my`: courses of the student's group or the teacher's.
  Future<List<Course>> myCourses() async =>
      _list(await _client.get('/api/courses/my'), Course.fromJson);

  /// `GET /api/courses/{id}/grades/my`: the student's own final result.
  Future<StudentGrade> myGrade(int courseId) async => StudentGrade.fromJson(
    _map(await _client.get('/api/courses/$courseId/grades/my')),
  );

  /// `GET /api/courses/{id}/grades`: the group list (teacher and curator).
  Future<List<StudentGrade>> courseGrades(int courseId) async => _list(
    await _client.get('/api/courses/$courseId/grades'),
    StudentGrade.fromJson,
  );

  /// `GET /api/courses/{id}/materials`.
  Future<List<CourseMaterial>> materials(int courseId) async => _list(
    await _client.get('/api/courses/$courseId/materials'),
    CourseMaterial.fromJson,
  );

  /// `GET /api/attendance/my` (students only): summary per course + history.
  Future<MyAttendance> myAttendance() async =>
      MyAttendance.fromJson(_map(await _client.get('/api/attendance/my')));

  /// `GET /api/courses/{id}/attendance`: held lessons and every student's
  /// summary (teacher of the course, curator of the group).
  Future<CourseAttendance> courseAttendance(int courseId) async =>
      CourseAttendance.fromJson(
        _map(await _client.get('/api/courses/$courseId/attendance')),
      );

  /// `GET /api/lessons/{id}/attendance`: the whole group with marks.
  Future<LessonAttendance> lessonAttendance(int lessonId) async =>
      LessonAttendance.fromJson(
        _map(await _client.get('/api/lessons/$lessonId/attendance')),
      );

  /// `PUT /api/lessons/{id}/attendance {marks}` (teacher of the course):
  /// creates or updates the listed marks; repeating it changes nothing.
  Future<LessonAttendance> markAttendance(
    int lessonId,
    List<AttendanceMark> marks,
  ) async => LessonAttendance.fromJson(
    _map(
      await _client.put(
        '/api/lessons/$lessonId/attendance',
        body: {
          'marks': [for (final m in marks) m.toJson()],
        },
      ),
    ),
  );

  /// `GET /api/payments/my?page&size` (students only).
  Future<MyPayments> myPayments() async => MyPayments.fromJson(
    _map(
      await _client.get(
        '/api/payments/my',
        query: {'page': 0, 'size': paymentsPageSize},
      ),
    ),
  );

  /// `POST /api/payments/my/pay {amount}`: a study payment, no real money.
  Future<void> pay(double amount) async {
    await _client.post('/api/payments/my/pay', body: {'amount': amount});
  }

  /// `2026-12-17` in local time.
  static String isoDate(DateTime d) =>
      '${d.year.toString().padLeft(4, '0')}-'
      '${d.month.toString().padLeft(2, '0')}-'
      '${d.day.toString().padLeft(2, '0')}';

  static Map<String, dynamic> _map(Object? json) {
    if (json is Map<String, dynamic>) return json;
    throw const ApiException(message: 'Некорректный ответ сервера');
  }

  static List<T> _list<T>(
    Object? json,
    T Function(Map<String, dynamic>) fromJson,
  ) {
    if (json is! List) {
      throw const ApiException(message: 'Некорректный ответ сервера');
    }
    return json.whereType<Map<String, dynamic>>().map(fromJson).toList();
  }
}

final learningApiProvider = Provider<LearningApi>(
  (ref) => LearningApi(ref.watch(apiClientProvider)),
);
