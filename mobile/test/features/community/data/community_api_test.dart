import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_client.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/features/community/data/community_api.dart';
import 'package:flow_mobile/features/community/data/models/chat_kind.dart';
import 'package:flutter_test/flutter_test.dart';

/// Answers every request with [body] and remembers the request (no network).
class _StubAdapter implements HttpClientAdapter {
  _StubAdapter(this.body, {this.status = 200});

  final Object? body;
  final int status;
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
      status,
      headers: {
        Headers.contentTypeHeader: ['application/json'],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

const Map<String, Object?> _message = {
  'id': 101,
  'chatId': 7,
  'authorId': 4,
  'authorName': 'Тимур Асанов',
  'body': 'Привет',
  'createdAt': '2026-12-15T10:31:00Z',
};

void main() {
  CommunityApi apiWith(_StubAdapter adapter) {
    final dio = Dio(BaseOptions(baseUrl: 'https://api.test'))
      ..httpClientAdapter = adapter;
    return CommunityApi(
      ApiClient(tokenStorage: InMemoryTokenStorage('jwt'), dio: dio),
    );
  }

  test('should_get_the_chats_with_their_unread_counters', () async {
    final adapter = _StubAdapter([
      {
        'id': 7,
        'kind': 'GROUP',
        'title': 'Д-23-2',
        'lastMessage': 'Привет',
        'lastMessageAt': '2026-12-15T10:31:00Z',
        'unread': 2,
      },
      {'id': 8, 'kind': 'DIRECT', 'title': 'Айдар Мамытов', 'unread': 0},
    ]);

    final chats = await apiWith(adapter).chats();

    expect(adapter.last?.method, 'GET');
    expect(adapter.last?.path, '/api/community/chats');
    expect(chats, hasLength(2));
    expect(chats.first.title, 'Д-23-2');
    expect(chats.first.unread, 2);
    expect(chats.last.kind, ChatKind.direct);
    expect(chats.last.lastMessage, isNull);
  });

  test('should_ask_for_the_latest_messages_when_there_is_no_cursor', () async {
    final adapter = _StubAdapter([_message]);

    final messages = await apiWith(adapter).messages(7);

    expect(adapter.last?.method, 'GET');
    expect(adapter.last?.path, '/api/community/chats/7/messages');
    // No `after`: the server returns the latest ones (and marks them read).
    expect(adapter.last?.queryParameters, {'limit': 100});
    expect(messages.single.body, 'Привет');
    expect(messages.single.authorId, 4);
  });

  test('should_ask_only_for_newer_messages_when_there_is_a_cursor', () async {
    final adapter = _StubAdapter(<Object>[]);

    final messages = await apiWith(adapter).messages(7, after: 101, limit: 50);

    expect(adapter.last?.queryParameters, {'limit': 50, 'after': 101});
    expect(messages, isEmpty);
  });

  test('should_post_the_text_when_a_message_is_sent', () async {
    final adapter = _StubAdapter(_message, status: 201);

    final message = await apiWith(adapter).send(7, 'Привет');

    expect(adapter.last?.method, 'POST');
    expect(adapter.last?.path, '/api/community/chats/7/messages');
    expect(adapter.last?.data, {'body': 'Привет'});
    expect(message.id, 101);
    expect(message.authorName, 'Тимур Асанов');
  });

  test('should_pass_the_server_message_when_the_chat_is_not_found', () async {
    final adapter = _StubAdapter({
      'title': 'Не найдено',
      'detail': 'Чат 7 не найден',
      'status': 404,
    }, status: 404);

    await expectLater(
      apiWith(adapter).messages(7),
      throwsA(
        isA<ApiException>()
            .having((e) => e.statusCode, 'status', 404)
            .having((e) => e.message, 'message', 'Чат 7 не найден'),
      ),
    );
  });

  test('should_throw_api_exception_when_a_list_is_not_a_list', () async {
    final adapter = _StubAdapter({'unexpected': true});

    await expectLater(
      apiWith(adapter).chats(),
      throwsA(
        isA<ApiException>().having(
          (e) => e.message,
          'message',
          'Некорректный ответ сервера',
        ),
      ),
    );
  });

  test('should_throw_api_exception_when_a_sent_message_is_not_an_object', () {
    final adapter = _StubAdapter(['unexpected']);

    expect(apiWith(adapter).send(7, 'Привет'), throwsA(isA<ApiException>()));
  });
}
