import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/learning_api.dart';
import '../data/models/learning_models.dart';

/// No automatic retry: a failed tab shows ErrorView with «Повторить» at once.
Duration? _noRetry(int retryCount, Object error) => null;

/// Which lessons «Расписание» shows: a day or a week around [date].
typedef ScheduleQuery = ({DateTime date, SchedulePeriod period});

final scheduleProvider = FutureProvider.autoDispose
    .family<Schedule, ScheduleQuery>(
      (ref, q) => ref.watch(learningApiProvider).schedule(q.date, q.period),
      retry: _noRetry,
    );

/// Shared by «Предметы», «Оценки» and «Материалы».
final myCoursesProvider = FutureProvider.autoDispose<List<Course>>(
  (ref) => ref.watch(learningApiProvider).myCourses(),
  retry: _noRetry,
);

final myGradeProvider = FutureProvider.autoDispose.family<StudentGrade, int>(
  (ref, courseId) => ref.watch(learningApiProvider).myGrade(courseId),
  retry: _noRetry,
);

final courseGradesProvider = FutureProvider.autoDispose
    .family<List<StudentGrade>, int>(
      (ref, courseId) => ref.watch(learningApiProvider).courseGrades(courseId),
      retry: _noRetry,
    );

final materialsProvider = FutureProvider.autoDispose
    .family<List<CourseMaterial>, int>(
      (ref, courseId) => ref.watch(learningApiProvider).materials(courseId),
      retry: _noRetry,
    );

final myPaymentsProvider = FutureProvider.autoDispose<MyPayments>(
  (ref) => ref.watch(learningApiProvider).myPayments(),
  retry: _noRetry,
);
