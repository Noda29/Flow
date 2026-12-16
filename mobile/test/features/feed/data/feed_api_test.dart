import 'dart:convert';
import 'dart:typed_data';

import 'package:dio/dio.dart';
import 'package:flow_mobile/core/api/api_client.dart';
import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/auth/token_storage.dart';
import 'package:flow_mobile/features/feed/data/feed_api.dart';
import 'package:flow_mobile/features/feed/data/models/feed_scope.dart';
import 'package:flutter_test/flutter_test.dart';

/// Answers every request with [body] (or an empty 204 when it is null) and
/// remembers the request (no network).
class _StubAdapter implements HttpClientAdapter {
  _StubAdapter(this.body, {this.status});

  final Object? body;
  final int? status;
  RequestOptions? last;

  @override
  Future<ResponseBody> fetch(
    RequestOptions options,
    Stream<Uint8List>? requestStream,
    Future<void>? cancelFuture,
  ) async {
    last = options;
    if (body == null) return ResponseBody.fromString('', status ?? 204);
    return ResponseBody.fromString(
      jsonEncode(body),
      status ?? 200,
      headers: {
        Headers.contentTypeHeader: ['application/json'],
      },
    );
  }

  @override
  void close({bool force = false}) {}
}

const Map<String, Object?> _post = {
  'id': 7,
  'authorId': 5,
  'authorName': 'Айдар Мамытов',
  'body': 'Привет, кампус',
  'createdAt': '2026-12-15T10:30:00Z',
  'likes': 2,
  'comments': 1,
  'likedByMe': true,
};

const Map<String, Object?> _comment = {
  'id': 31,
  'postId': 7,
  'authorId': 4,
  'authorName': 'Тимур Асанов',
  'body': 'Класс!',
  'createdAt': '2026-12-15T11:00:00Z',
};

void main() {
  FeedApi apiWith(_StubAdapter adapter) {
    final dio = Dio(BaseOptions(baseUrl: 'https://api.test'))
      ..httpClientAdapter = adapter;
    return FeedApi(
      ApiClient(tokenStorage: InMemoryTokenStorage('jwt'), dio: dio),
    );
  }

  group('feed', () {
    test('should_ask_for_the_first_page_of_the_campus_feed', () async {
      final adapter = _StubAdapter({
        'items': [_post],
        'page': 0,
        'size': 20,
        'total': 1,
      });

      final page = await apiWith(adapter).feed();

      expect(adapter.last!.method, 'GET');
      expect(adapter.last!.path, '/api/feed');
      expect(adapter.last!.queryParameters, {
        'scope': 'ALL',
        'page': 0,
        'size': 20,
      });
      expect(page.items.single.id, 7);
      expect(page.items.single.likedByMe, isTrue);
      expect(page.total, 1);
    });

    test('should_send_the_scope_the_page_and_the_size', () async {
      final adapter = _StubAdapter({
        'items': <Object>[],
        'page': 2,
        'size': 5,
        'total': 0,
      });

      await apiWith(adapter).feed(scope: FeedScope.following, page: 2, size: 5);

      expect(adapter.last!.queryParameters, {
        'scope': 'FOLLOWING',
        'page': 2,
        'size': 5,
      });
    });

    test('should_fail_with_a_message_when_the_answer_is_not_a_page', () async {
      final adapter = _StubAdapter(['not', 'a', 'page']);

      await expectLater(
        apiWith(adapter).feed(),
        throwsA(
          isA<ApiException>().having(
            (e) => e.message,
            'message',
            'Некорректный ответ сервера',
          ),
        ),
      );
    });
  });

  group('posts', () {
    test('should_publish_a_post_and_return_its_id', () async {
      final adapter = _StubAdapter({'id': 41}, status: 201);

      final id = await apiWith(adapter).publish('Новый пост');

      expect(adapter.last!.method, 'POST');
      expect(adapter.last!.path, '/api/feed/posts');
      expect(adapter.last!.data, {'body': 'Новый пост'});
      expect(id, 41);
    });

    test('should_fail_when_the_server_does_not_say_the_id', () async {
      final adapter = _StubAdapter({'ok': true}, status: 201);

      await expectLater(
        apiWith(adapter).publish('Текст'),
        throwsA(isA<ApiException>()),
      );
    });

    test('should_delete_a_post', () async {
      final adapter = _StubAdapter(null);

      await apiWith(adapter).deletePost(7);

      expect(adapter.last!.method, 'DELETE');
      expect(adapter.last!.path, '/api/feed/posts/7');
    });

    test('should_report_a_forbidden_delete_with_its_status', () async {
      final adapter = _StubAdapter({
        'title': 'Forbidden',
        'detail': 'Удалить пост может только автор',
        'status': 403,
      }, status: 403);

      await expectLater(
        apiWith(adapter).deletePost(7),
        throwsA(
          isA<ApiException>()
              .having((e) => e.statusCode, 'status', 403)
              .having((e) => e.isNotFound, 'isNotFound', isFalse),
        ),
      );
    });

    test('should_report_a_post_that_is_gone_as_not_found', () async {
      final adapter = _StubAdapter({
        'title': 'Not Found',
        'detail': 'Пост 7 не найден',
        'status': 404,
      }, status: 404);

      await expectLater(
        apiWith(adapter).deletePost(7),
        throwsA(isA<ApiException>().having((e) => e.isNotFound, 'nf', isTrue)),
      );
    });
  });

  group('likes', () {
    test('should_like_with_a_post_and_unlike_with_a_delete', () async {
      final adapter = _StubAdapter(null);
      final api = apiWith(adapter);

      await api.like(7);
      expect(adapter.last!.method, 'POST');
      expect(adapter.last!.path, '/api/feed/posts/7/like');

      await api.unlike(7);
      expect(adapter.last!.method, 'DELETE');
      expect(adapter.last!.path, '/api/feed/posts/7/like');
    });
  });

  group('comments', () {
    test('should_ask_for_a_page_of_comments_of_a_post', () async {
      final adapter = _StubAdapter({
        'items': [_comment],
        'page': 1,
        'size': 50,
        'total': 51,
      });

      final page = await apiWith(adapter).comments(7, page: 1);

      expect(adapter.last!.method, 'GET');
      expect(adapter.last!.path, '/api/feed/posts/7/comments');
      expect(adapter.last!.queryParameters, {'page': 1, 'size': 50});
      expect(page.items.single.body, 'Класс!');
      expect(page.total, 51);
      expect(page.hasNext, isFalse);
    });

    test('should_send_the_text_and_return_the_saved_comment', () async {
      final adapter = _StubAdapter(_comment, status: 201);

      final comment = await apiWith(adapter).addComment(7, 'Класс!');

      expect(adapter.last!.method, 'POST');
      expect(adapter.last!.path, '/api/feed/posts/7/comments');
      // The request names the text `text`; the answer names it `body`.
      expect(adapter.last!.data, {'text': 'Класс!'});
      expect(comment.id, 31);
      expect(comment.body, 'Класс!');
      expect(comment.authorName, 'Тимур Асанов');
    });

    test('should_delete_a_comment', () async {
      final adapter = _StubAdapter(null);

      await apiWith(adapter).deleteComment(31);

      expect(adapter.last!.method, 'DELETE');
      expect(adapter.last!.path, '/api/feed/comments/31');
    });

    test('should_fail_when_the_saved_comment_is_not_an_object', () async {
      final adapter = _StubAdapter([1, 2], status: 201);

      await expectLater(
        apiWith(adapter).addComment(7, 'Текст'),
        throwsA(isA<ApiException>()),
      );
    });
  });

  group('authors', () {
    test('should_ask_for_classmates_and_read_them', () async {
      final adapter = _StubAdapter([
        {'id': 9, 'fullName': 'Нурлан Токтогулов', 'score': 4},
        {'id': 10, 'fullName': 'Айгерим Жумабекова', 'score': 3},
      ]);

      final authors = await apiWith(adapter).recommendations();

      expect(adapter.last!.method, 'GET');
      expect(adapter.last!.path, '/api/feed/recommendations');
      expect(adapter.last!.queryParameters, {'mode': 'SAME_GROUP', 'limit': 5});
      expect(authors.map((a) => a.fullName), [
        'Нурлан Токтогулов',
        'Айгерим Жумабекова',
      ]);
    });

    test('should_fail_when_the_recommendations_are_not_a_list', () async {
      final adapter = _StubAdapter({'items': <Object>[]});

      await expectLater(
        apiWith(adapter).recommendations(),
        throwsA(isA<ApiException>()),
      );
    });

    test('should_follow_an_author', () async {
      final adapter = _StubAdapter(null);

      await apiWith(adapter).follow(9);

      expect(adapter.last!.method, 'POST');
      expect(adapter.last!.path, '/api/feed/authors/9/follow');
    });
  });
}
