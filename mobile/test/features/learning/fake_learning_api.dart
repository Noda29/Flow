import 'dart:async';

import 'package:flow_mobile/core/api/page_response.dart';
import 'package:flow_mobile/features/learning/data/learning_api.dart';
import 'package:flow_mobile/features/learning/data/models/attendance_models.dart';
import 'package:flow_mobile/features/learning/data/models/learning_models.dart';

/// LearningApi without HTTP. Each `*Result` is a value, an error to throw,
/// or a [Completer] whose future is returned (to keep a tab loading).
class FakeLearningApi implements LearningApi {
  Object scheduleResult = const Schedule(lessons: []);
  Object coursesResult = const <Course>[];
  Object gradeResult = const StudentGrade(studentName: '', gradedWorks: 0);
  Object groupGradesResult = const <StudentGrade>[];
  Object materialsResult = const <CourseMaterial>[];
  Object paymentsResult = const MyPayments(
    balance: Balance(totalCharged: 0, totalPaid: 0, debt: 0, currency: 'KGS'),
    entries: PageResponse(items: [], page: 0, size: 20, total: 0),
  );
  Object? payError;
  Object myAttendanceResult = const MyAttendance(
    overall: AttendanceSummary(),
    courses: [],
    history: [],
  );
  Object courseAttendanceResult = const CourseAttendance(
    courseId: 0,
    lessons: [],
    students: [],
  );
  Object lessonAttendanceResult = const LessonAttendance(
    lessonId: 0,
    students: [],
  );
  Object? markError;

  /// Every `PUT /api/lessons/{id}/attendance`: lesson id and the marks sent.
  final List<({int lessonId, List<AttendanceMark> marks})> markCalls = [];

  final List<({DateTime date, SchedulePeriod period})> scheduleCalls = [];
  final List<double> payments = [];

  Future<T> _answer<T>(Object result) {
    if (result is Completer<T>) return result.future;
    if (result is T) return Future<T>.value(result as T);
    return Future<T>.error(result);
  }

  @override
  Future<Schedule> schedule(DateTime date, SchedulePeriod period) {
    scheduleCalls.add((date: date, period: period));
    return _answer(scheduleResult);
  }

  @override
  Future<List<Course>> myCourses() => _answer(coursesResult);

  @override
  Future<StudentGrade> myGrade(int courseId) => _answer(gradeResult);

  @override
  Future<List<StudentGrade>> courseGrades(int courseId) =>
      _answer(groupGradesResult);

  @override
  Future<List<CourseMaterial>> materials(int courseId) =>
      _answer(materialsResult);

  @override
  Future<MyPayments> myPayments() => _answer(paymentsResult);

  @override
  Future<void> pay(double amount) async {
    payments.add(amount);
    final error = payError;
    if (error != null) throw error;
  }

  @override
  Future<MyAttendance> myAttendance() => _answer(myAttendanceResult);

  @override
  Future<CourseAttendance> courseAttendance(int courseId) =>
      _answer(courseAttendanceResult);

  @override
  Future<LessonAttendance> lessonAttendance(int lessonId) =>
      _answer(lessonAttendanceResult);

  @override
  Future<LessonAttendance> markAttendance(
    int lessonId,
    List<AttendanceMark> marks,
  ) async {
    markCalls.add((lessonId: lessonId, marks: marks));
    final error = markError;
    if (error != null) throw error;
    return LessonAttendance(lessonId: lessonId, students: const []);
  }
}
