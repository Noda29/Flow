import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_client.dart';
import 'package:flow_mobile/core/api/page_response.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/features/notifications/data/models/flow_notification.dart';
import 'package:flow_mobile/features/notifications/data/notifications_api.dart';
import 'package:flutter_test/flutter_test.dart';

/// Answers every request with [body] and remembers the request (no network).
class _StubAdapter implements HttpClientAdapter {
  _StubAdapter(this.body);

  final Object body;
  RequestOptions? last;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    last = options;
    return ResponseBody.fromString(
      jsonEncode(body),
      200,
      headers: {
        Headers.contentTypeHeader: ['application/json'],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

void main() {
  group('FlowNotification', () {
    test('should_parse_all_fields_when_json_is_complete', () {
      final n = FlowNotification.fromJson({
        'id': 7,
        'type': 'HIGH_RISK',
        'title': 'Риск не успеть',
        'body': 'Курсовая: 83%',
        'taskId': 12,
        'createdAt': '2026-12-15T09:30:00Z',
        'read': false,
      });

      expect(n.id, 7);
      expect(n.type, NotificationType.highRisk);
      expect(n.isImportant, isTrue);
      expect(n.title, 'Риск не успеть');
      expect(n.body, 'Курсовая: 83%');
      expect(n.taskId, 12);
      expect(n.createdAt, DateTime.utc(2026, 12, 15, 9, 30).toLocal());
      expect(n.read, isFalse);
      expect(n.markedRead().read, isTrue);
      expect(n.markedRead().title, n.title);
    });

    test('should_parse_new_trigger_types_when_backend_sends_them', () {
      NotificationType? typeOf(String code) =>
          FlowNotification.fromJson({'id': 1, 'type': code}).type;

      expect(typeOf('TASK_GRADED'), NotificationType.taskGraded);
      expect(typeOf('DEADLINE_SOON'), NotificationType.deadlineSoon);
      expect(typeOf('NEW_MESSAGE'), NotificationType.newMessage);
      expect(typeOf('NEW_COMMENT'), NotificationType.newComment);
    });

    test('should_keep_unknown_type_as_null_when_server_adds_new_type', () {
      final n = FlowNotification.fromJson({'id': 1, 'type': 'SOMETHING_NEW'});

      expect(n.type, isNull);
      expect(n.isImportant, isFalse);
      expect(n.read, isFalse);
      expect(n.title, '');
    });

    test('should_round_trip_when_serialized_to_json', () {
      final json = {
        'id': 3,
        'type': 'WORK_ACCEPTED',
        'title': 'Работа принята',
        'body': null,
        'taskId': null,
        'createdAt': '2026-12-15T09:30:00.000Z',
        'read': true,
      };

      expect(FlowNotification.fromJson(json).toJson(), json);
    });

    test('should_parse_page_when_list_is_returned', () {
      final page = PageResponse.fromJson({
        'items': [
          {'id': 1, 'title': 'A', 'read': true},
          {'id': 2, 'title': 'B'},
        ],
        'page': 0,
        'size': 2,
        'total': 5,
      }, FlowNotification.fromJson);

      expect(page.items.map((n) => n.id), [1, 2]);
      expect(page.hasNext, isTrue);
    });
  });

  group('NotificationsApi', () {
    NotificationsApi apiWith(_StubAdapter adapter) {
      final dio = Dio(BaseOptions(baseUrl: 'https://api.test'))
        ..httpClientAdapter = adapter;
      return NotificationsApi(
        ApiClient(tokenStorage: InMemoryTokenStorage('jwt'), dio: dio),
      );
    }

    test('should_send_filter_and_page_when_list_is_requested', () async {
      final adapter = _StubAdapter({
        'items': [],
        'page': 1,
        'size': 20,
        'total': 0,
      });

      await apiWith(adapter).list(unreadOnly: true, page: 1);

      expect(adapter.last?.path, '/api/notifications');
      expect(adapter.last?.queryParameters, {
        'unreadOnly': true,
        'page': 1,
        'size': 20,
      });
    });

    test('should_post_read_when_one_notification_is_marked', () async {
      final adapter = _StubAdapter({'id': 9, 'title': 'X', 'read': true});

      final n = await apiWith(adapter).markRead(9);

      expect(adapter.last?.method, 'POST');
      expect(adapter.last?.path, '/api/notifications/9/read');
      expect(n.read, isTrue);
    });

    test('should_post_read_all_and_return_marked_count', () async {
      final adapter = _StubAdapter({'marked': 4});

      final marked = await apiWith(adapter).markAllRead();

      expect(adapter.last?.path, '/api/notifications/read-all');
      expect(marked, 4);
    });

    test('should_read_unread_count', () async {
      final adapter = _StubAdapter({'unread': 3});

      expect(await apiWith(adapter).unreadCount(), 3);
      expect(adapter.last?.path, '/api/notifications/unread-count');
    });
  });
}
