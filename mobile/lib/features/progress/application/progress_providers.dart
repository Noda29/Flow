import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/models/gpa_models.dart';
import '../data/models/progress_models.dart';
import '../data/progress_api.dart';

/// No automatic retry: a failed card shows ErrorView with «Повторить» at once
/// (and pull-to-refresh does not hang while Riverpod retries in background).
Duration? _noRetry(int retryCount, Object error) => null;

final monthProgressProvider = FutureProvider.autoDispose<MonthProgress>(
  (ref) => ref.watch(progressApiProvider).month(),
  retry: _noRetry,
);

final weekLoadProvider = FutureProvider.autoDispose<WeekLoad>(
  (ref) => ref.watch(progressApiProvider).week(),
  retry: _noRetry,
);

final weekTrendProvider = FutureProvider.autoDispose<List<WeekTrend>>(
  (ref) => ref.watch(progressApiProvider).trend(),
  retry: _noRetry,
);

final courseProgressProvider = FutureProvider.autoDispose<List<CourseProgress>>(
  (ref) => ref.watch(progressApiProvider).courses(),
  retry: _noRetry,
);

final gpaProvider = FutureProvider.autoDispose<GpaSummary>(
  (ref) => ref.watch(progressApiProvider).myGpa(),
  retry: _noRetry,
);
