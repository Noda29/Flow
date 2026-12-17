import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../data/models/profile.dart';
import '../data/profile_api.dart';

/// No automatic retry: the screen shows ErrorView with «Повторить» at once.
Duration? _noRetry(int retryCount, Object error) => null;

final profileProvider = FutureProvider.autoDispose<Profile>(
  (ref) => ref.watch(profileApiProvider).load(),
  retry: _noRetry,
);
