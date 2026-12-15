import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_client.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flutter_test/flutter_test.dart';

/// Answers every request with [status] and [body], remembering the request.
class _StubAdapter implements HttpClientAdapter {
  _StubAdapter(this.status, this.body);

  final int status;
  final Map<String, Object?> body;
  RequestOptions? lastRequest;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    lastRequest = options;
    return ResponseBody.fromString(
      jsonEncode(body),
      status,
      headers: {
        Headers.contentTypeHeader: ['application/problem+json'],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

void main() {
  ApiClient clientWith(_StubAdapter adapter, TokenStorage tokens) {
    final dio = Dio(BaseOptions(baseUrl: 'https://api.test'))
      ..httpClientAdapter = adapter;
    return ApiClient(tokenStorage: tokens, dio: dio);
  }

  test('should_send_bearer_token_when_user_is_signed_in', () async {
    final adapter = _StubAdapter(200, {'id': 1});
    final client = clientWith(adapter, InMemoryTokenStorage('jwt-token'));

    final json = await client.get('/api/users/me');

    expect(json, {'id': 1});
    expect(adapter.lastRequest?.headers['Authorization'], 'Bearer jwt-token');
  });

  test('should_clear_token_and_notify_when_server_returns_401', () async {
    final tokens = InMemoryTokenStorage('expired');
    final client = clientWith(
      _StubAdapter(401, {'title': 'Требуется вход', 'status': 401}),
      tokens,
    );
    var notified = 0;
    client.unauthorized.listen((_) => notified++);

    await expectLater(
      client.get('/api/dashboard'),
      throwsA(
        isA<ApiException>()
            .having((e) => e.statusCode, 'statusCode', 401)
            .having((e) => e.message, 'message', 'Требуется вход'),
      ),
    );
    await Future<void>.delayed(Duration.zero);

    expect(tokens.token, isNull);
    expect(notified, 1);
  });

  test(
    'should_not_report_expired_session_when_login_fails_without_token',
    () async {
      final client = clientWith(
        _StubAdapter(401, {
          'detail': 'Неверный логин или пароль',
          'status': 401,
        }),
        InMemoryTokenStorage(),
      );
      var notified = 0;
      client.unauthorized.listen((_) => notified++);

      await expectLater(
        client.post('/api/auth/login', body: {'email': 'a@b.c'}),
        throwsA(
          isA<ApiException>().having(
            (e) => e.message,
            'message',
            'Неверный логин или пароль',
          ),
        ),
      );
      await Future<void>.delayed(Duration.zero);

      expect(notified, 0);
    },
  );
}
