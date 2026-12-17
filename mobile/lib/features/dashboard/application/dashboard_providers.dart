import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/dashboard_api.dart';
import '../data/models/dashboard.dart';

/// No automatic retry: the screen shows ErrorView with «Повторить» at once.
Duration? _noRetry(int retryCount, Object error) => null;

final dashboardProvider = FutureProvider.autoDispose<Dashboard>(
  (ref) => ref.watch(dashboardApiProvider).load(),
  retry: _noRetry,
);
