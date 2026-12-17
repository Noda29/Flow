import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import 'models/dashboard.dart';

/// «Главная» of the current user (every role).
/// Contract: frontend/src/api/generated/dashboard/dashboard.ts.
class DashboardApi {
  const DashboardApi(this._client);

  final ApiClient _client;

  /// `GET /api/dashboard`: all blocks of the screen in one request.
  Future<Dashboard> load() async {
    final json = await _client.get('/api/dashboard');
    if (json is! Map<String, dynamic>) {
      throw const ApiException(message: 'Некорректный ответ сервера');
    }
    return Dashboard.fromJson(json);
  }
}

final dashboardApiProvider = Provider<DashboardApi>(
  (ref) => DashboardApi(ref.watch(apiClientProvider)),
);
