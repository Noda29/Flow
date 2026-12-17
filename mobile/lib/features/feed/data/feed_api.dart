import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_client.dart';
import '../../../core/api/api_exception.dart';
import '../../../core/api/page_response.dart';
import 'models/feed_post.dart';
import 'models/feed_scope.dart';
import 'models/post_comment.dart';
import 'models/recommended_author.dart';

/// The campus feed: text posts, likes, comments and «кого почитать».
/// Contract: frontend/src/api/generated/feed/feed.ts and backend
/// `app.flow.feed.api.FeedController`.
class FeedApi {
  const FeedApi(this._client);

  final ApiClient _client;

  /// Posts per page (the server allows 1..100, default 20).
  static const int pageSize = 20;

  /// Comments per page (the server allows 1..100, default 20).
  static const int commentsPageSize = 50;

  /// How many authors the «Рекомендуемые авторы» block asks for (1..20).
  static const int recommendationsLimit = 5;

  /// The app stops a post at this many characters, like the web page does
  /// (the server takes up to 5000).
  static const int postMaxLength = 2000;

  /// The most characters the server takes in a comment.
  static const int commentMaxLength = 1000;

  /// `GET /api/feed?scope&page&size`: the newest posts first.
  Future<PageResponse<FeedPost>> feed({
    FeedScope scope = FeedScope.all,
    int page = 0,
    int size = pageSize,
  }) async => PageResponse.fromJson(
    _map(
      await _client.get(
        '/api/feed',
        query: {'scope': scope.apiName, 'page': page, 'size': size},
      ),
    ),
    FeedPost.fromJson,
  );

  /// `POST /api/feed/posts` (201): the id of the new post. The server refuses
  /// a blank text and one over 5000 characters.
  Future<int> publish(String body) async {
    final id = _map(
      await _client.post('/api/feed/posts', body: {'body': body}),
    )['id'];
    if (id is num) return id.toInt();
    throw const ApiException(message: 'Некорректный ответ сервера');
  }

  /// `DELETE /api/feed/posts/{id}` (204): only the author may; others get 403.
  Future<void> deletePost(int postId) async {
    await _client.delete('/api/feed/posts/$postId');
  }

  /// `POST /api/feed/posts/{id}/like` (204): liking twice changes nothing.
  Future<void> like(int postId) async {
    await _client.post('/api/feed/posts/$postId/like');
  }

  /// `DELETE /api/feed/posts/{id}/like` (204).
  Future<void> unlike(int postId) async {
    await _client.delete('/api/feed/posts/$postId/like');
  }

  /// `GET /api/feed/posts/{id}/comments?page&size`: the oldest first. 404 when
  /// the post is gone.
  Future<PageResponse<PostComment>> comments(
    int postId, {
    int page = 0,
    int size = commentsPageSize,
  }) async => PageResponse.fromJson(
    _map(
      await _client.get(
        '/api/feed/posts/$postId/comments',
        query: {'page': page, 'size': size},
      ),
    ),
    PostComment.fromJson,
  );

  /// `POST /api/feed/posts/{id}/comments` (201): the saved comment. The server
  /// refuses a blank text and one over 1000 characters.
  Future<PostComment> addComment(int postId, String text) async =>
      PostComment.fromJson(
        _map(
          await _client.post(
            '/api/feed/posts/$postId/comments',
            body: {'text': text},
          ),
        ),
      );

  /// `DELETE /api/feed/comments/{id}` (204): the author of the comment or the
  /// author of the post may; others get 403.
  Future<void> deleteComment(int commentId) async {
    await _client.delete('/api/feed/comments/$commentId');
  }

  /// `POST /api/feed/authors/{id}/follow` (204).
  Future<void> follow(int authorId) async {
    await _client.post('/api/feed/authors/$authorId/follow');
  }

  /// `GET /api/feed/recommendations?mode=SAME_GROUP&limit`: classmates who
  /// write, the best first. Never the student and never somebody they follow.
  Future<List<RecommendedAuthor>> recommendations({
    int limit = recommendationsLimit,
  }) async {
    final json = await _client.get(
      '/api/feed/recommendations',
      query: {'mode': 'SAME_GROUP', 'limit': limit},
    );
    if (json is List) {
      return json
          .whereType<Map<String, dynamic>>()
          .map(RecommendedAuthor.fromJson)
          .toList(growable: false);
    }
    throw const ApiException(message: 'Некорректный ответ сервера');
  }

  static Map<String, dynamic> _map(Object? json) {
    if (json is Map<String, dynamic>) return json;
    throw const ApiException(message: 'Некорректный ответ сервера');
  }
}

final feedApiProvider = Provider<FeedApi>(
  (ref) => FeedApi(ref.watch(apiClientProvider)),
);
