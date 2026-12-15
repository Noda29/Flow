import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import '../../../core/api/page_response.dart';
import 'models/flow_notification.dart';

/// Notifications of the current user (every role).
/// Contract: frontend/src/api/generated/notifications/notifications.ts and
/// backend `app.flow.notification.api.NotificationController`.
class NotificationsApi {
  const NotificationsApi(this._client);

  final ApiClient _client;

  /// Page size of the list (server allows 1..100, default 20).
  static const int pageSize = 20;

  /// `GET /api/notifications?unreadOnly&page&size`: newest first.
  Future<PageResponse<FlowNotification>> list({
    bool unreadOnly = false,
    int page = 0,
    int size = pageSize,
  }) async => PageResponse.fromJson(
    _map(
      await _client.get(
        '/api/notifications',
        query: {'unreadOnly': unreadOnly, 'page': page, 'size': size},
      ),
    ),
    FlowNotification.fromJson,
  );

  /// `GET /api/notifications/unread-count` → `{"unread": n}`.
  Future<int> unreadCount() async =>
      ((_map(await _client.get('/api/notifications/unread-count'))['unread'])
              as num?)
          ?.toInt() ??
      0;

  /// `POST /api/notifications/{id}/read` → the notification, now read.
  Future<FlowNotification> markRead(int id) async => FlowNotification.fromJson(
    _map(await _client.post('/api/notifications/$id/read')),
  );

  /// `POST /api/notifications/read-all` → `{"marked": n}`.
  Future<int> markAllRead() async =>
      ((_map(await _client.post('/api/notifications/read-all'))['marked'])
              as num?)
          ?.toInt() ??
      0;

  static Map<String, dynamic> _map(Object? json) {
    if (json is Map<String, dynamic>) return json;
    throw const ApiException(message: 'Некорректный ответ сервера');
  }
}

final notificationsApiProvider = Provider<NotificationsApi>(
  (ref) => NotificationsApi(ref.watch(apiClientProvider)),
);
