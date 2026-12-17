import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import '../../../core/auth/user.dart';
import 'models/profile.dart';

/// Profile of the signed-in user.
/// Contract: frontend/src/api/generated/users/users.ts (`/api/users/me`) and
/// schedule/schedule.ts (`/api/courses/my` for the group code).
class ProfileApi {
  const ProfileApi(this._client);

  final ApiClient _client;

  /// `GET /api/users/me`, then the group code of a student. A failed course
  /// request only leaves the group empty: the card is still worth showing.
  Future<Profile> load() async {
    final me = await _client.get('/api/users/me');
    if (me is! Map<String, dynamic>) {
      throw const ApiException(message: 'Некорректный ответ сервера');
    }
    String? groupCode;
    if (UserRole.fromCode(me['role'] as String?) == UserRole.student) {
      try {
        final courses = await _client.get('/api/courses/my');
        if (courses is List) {
          groupCode = courses
              .whereType<Map<String, dynamic>>()
              .map((c) => c['groupCode'])
              .whereType<String>()
              .firstOrNull;
        }
      } on ApiException {
        groupCode = null;
      }
    }
    return Profile.fromJson(me, groupCode: groupCode);
  }
}

final profileApiProvider = Provider<ProfileApi>(
  (ref) => ProfileApi(ref.watch(apiClientProvider)),
);
