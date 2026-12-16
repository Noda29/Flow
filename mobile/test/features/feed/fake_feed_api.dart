import 'dart:async';
import 'dart:math' as math;

import 'package:flow_mobile/core/api/api_exception.dart';
import 'package:flow_mobile/core/api/page_response.dart';
import 'package:flow_mobile/core/auth/auth_notifier.dart';
import 'package:flow_mobile/core/auth/auth_state.dart';
import 'package:flow_mobile/core/auth/user.dart';
import 'package:flow_mobile/features/feed/data/feed_api.dart';
import 'package:flow_mobile/features/feed/data/models/feed_post.dart';
import 'package:flow_mobile/features/feed/data/models/feed_scope.dart';
import 'package:flow_mobile/features/feed/data/models/post_comment.dart';
import 'package:flow_mobile/features/feed/data/models/recommended_author.dart';

/// Today at [hour]:[minute] (local time): shown as `сегодня, HH:mm` whatever
/// day the tests run on.
DateTime todayAt(int hour, [int minute = 0]) {
  final now = DateTime.now();
  return DateTime(now.year, now.month, now.day, hour, minute);
}

/// A post of somebody else (author 5) unless [authorId] says otherwise.
FeedPost postOf(
  int id, {
  int authorId = FakeFeedApi.otherId,
  String authorName = FakeFeedApi.otherName,
  String? body,
  int likes = 0,
  int comments = 0,
  bool likedByMe = false,
  DateTime? createdAt,
}) => FeedPost(
  id: id,
  authorId: authorId,
  authorName: authorName,
  body: body ?? 'Пост $id',
  createdAt: createdAt ?? todayAt(10, 30),
  likes: likes,
  comments: comments,
  likedByMe: likedByMe,
);

/// A post of the signed-in student.
FeedPost myPostOf(int id, {String? body, int likes = 0, int comments = 0}) =>
    postOf(
      id,
      authorId: FakeFeedApi.myId,
      authorName: FakeFeedApi.myName,
      body: body,
      likes: likes,
      comments: comments,
    );

/// A comment of somebody else (author 5) unless [authorId] says otherwise.
PostComment commentOf(
  int id, {
  int postId = 1,
  int authorId = FakeFeedApi.otherId,
  String authorName = FakeFeedApi.otherName,
  String? body,
  DateTime? createdAt,
}) => PostComment(
  id: id,
  postId: postId,
  authorId: authorId,
  authorName: authorName,
  body: body ?? 'Комментарий $id',
  createdAt: createdAt ?? todayAt(11, 15),
);

RecommendedAuthor authorOf(int id, [String? name]) =>
    RecommendedAuthor(id: id, fullName: name ?? 'Автор $id', score: 10);

/// Signed-in user without a network: replaces the real [AuthNotifier].
class FakeAuth extends AuthNotifier {
  FakeAuth(this._user);

  final User _user;

  @override
  AuthState build() => Authenticated(_user);
}

User studentUser({int id = FakeFeedApi.myId}) => User(
  id: id,
  email: 'student@flow.edu',
  fullName: FakeFeedApi.myName,
  role: UserRole.student,
);

/// FeedApi without HTTP: an in-memory backend that behaves like the real one.
/// «Подписки» are the posts of the followed authors and the student's own;
/// liking twice changes nothing; only the author deletes a post; the author
/// of a comment or of its post deletes the comment; a post that does not
/// exist is 404.
///
/// * `failWith('like', error)` makes the call throw (after its gate, if any);
/// * `hold('like')` holds the call until the returned completer completes;
/// * the lists at the end say what the screens asked for.
class FakeFeedApi implements FeedApi {
  FakeFeedApi({
    List<FeedPost>? posts,
    Map<int, List<PostComment>>? comments,
    List<RecommendedAuthor>? authors,
    Set<int>? followed,
  }) : _posts = [...?posts],
       _comments = {
         for (final entry
             in (comments ?? const <int, List<PostComment>>{}).entries)
           entry.key: [...entry.value],
       },
       authors = [...?authors],
       followed = {...?followed};

  /// The signed-in student and two other people of the group.
  static const int myId = 4;
  static const String myName = 'Тимур Асанов';
  static const int otherId = 5;
  static const String otherName = 'Айдар Мамытов';
  static const int thirdId = 6;
  static const String thirdName = 'Нурлан Токтогулов';

  /// The posts the server holds, the newest first.
  final List<FeedPost> _posts;
  final Map<int, List<PostComment>> _comments;

  /// What `GET /recommendations` returns.
  List<RecommendedAuthor> authors;

  /// The authors the student follows.
  final Set<int> followed;

  final Map<String, Object> _errors = {};
  final Map<String, Completer<void>> _gates = {};

  final List<({FeedScope scope, int page, int size})> feedCalls = [];
  final List<({int postId, int page, int size})> commentCalls = [];
  final List<String> published = [];
  final List<int> deletedPosts = [];

  /// Likes and unlikes that were sent (also the ones that failed).
  final List<int> likedPosts = [];
  final List<int> unlikedPosts = [];
  final List<({int postId, String text})> addedComments = [];
  final List<int> deletedComments = [];
  final List<int> followedAuthors = [];
  int recommendationCalls = 0;

  int _nextId = 1000;

  /// The posts the server holds, the newest first.
  List<FeedPost> get posts => List.unmodifiable(_posts);

  /// The comments the server holds under [postId], the oldest first.
  List<PostComment> commentsOf(int postId) =>
      List.unmodifiable(_comments[postId] ?? const <PostComment>[]);

  /// Makes every call named [call] fail with [error]: `feed`, `publish`,
  /// `deletePost`, `like`, `unlike`, `comments`, `addComment`,
  /// `deleteComment`, `follow`, `recommendations`.
  void failWith(String call, Object error) => _errors[call] = error;

  void stopFailing(String call) => _errors.remove(call);

  /// Holds every call named [call] until the completer completes.
  Completer<void> hold(String call) => _gates[call] = Completer<void>();

  /// Somebody else publishes a post: it is the newest.
  FeedPost publishAs(
    int authorId,
    String authorName,
    String body, {
    DateTime? at,
  }) {
    final post = postOf(
      _nextId++,
      authorId: authorId,
      authorName: authorName,
      body: body,
      createdAt: at ?? todayAt(12, 0),
    );
    _posts.insert(0, post);
    return post;
  }

  /// The post disappears from the server without the student doing it (its
  /// author deleted it on another device).
  void dropPost(int postId) {
    _posts.removeWhere((post) => post.id == postId);
    _comments.remove(postId);
  }

  Future<void> _enter(String call) async {
    final gate = _gates[call];
    if (gate != null) await gate.future;
    final error = _errors[call];
    if (error != null) throw error;
  }

  int _indexOfPost(int postId) {
    final index = _posts.indexWhere((post) => post.id == postId);
    if (index < 0) {
      throw ApiException(message: 'Пост $postId не найден', statusCode: 404);
    }
    return index;
  }

  void _count(int postId, int delta) {
    final index = _posts.indexWhere((post) => post.id == postId);
    if (index < 0) return;
    final post = _posts[index];
    _posts[index] = post.copyWith(comments: math.max(0, post.comments + delta));
  }

  @override
  Future<PageResponse<FeedPost>> feed({
    FeedScope scope = FeedScope.all,
    int page = 0,
    int size = FeedApi.pageSize,
  }) async {
    feedCalls.add((scope: scope, page: page, size: size));
    await _enter('feed');
    final visible = _posts
        .where(
          (post) =>
              scope == FeedScope.all ||
              post.authorId == myId ||
              followed.contains(post.authorId),
        )
        .toList();
    final start = page * size;
    final items = start >= visible.length
        ? <FeedPost>[]
        : visible.sublist(start, math.min(start + size, visible.length));
    return PageResponse(
      items: items,
      page: page,
      size: size,
      total: visible.length,
    );
  }

  @override
  Future<int> publish(String body) async {
    await _enter('publish');
    published.add(body);
    final post = postOf(
      _nextId++,
      authorId: myId,
      authorName: myName,
      body: body,
      createdAt: todayAt(12, 5),
    );
    _posts.insert(0, post);
    return post.id;
  }

  @override
  Future<void> deletePost(int postId) async {
    await _enter('deletePost');
    final index = _indexOfPost(postId);
    if (_posts[index].authorId != myId) {
      throw const ApiException(
        message: 'Удалить пост может только автор',
        statusCode: 403,
      );
    }
    deletedPosts.add(postId);
    _posts.removeAt(index);
    _comments.remove(postId);
  }

  @override
  Future<void> like(int postId) async {
    likedPosts.add(postId); // the request has left, whatever the answer
    await _enter('like');
    final index = _indexOfPost(postId);
    final post = _posts[index];
    if (!post.likedByMe) {
      _posts[index] = post.copyWith(likedByMe: true, likes: post.likes + 1);
    }
  }

  @override
  Future<void> unlike(int postId) async {
    unlikedPosts.add(postId); // the request has left, whatever the answer
    await _enter('unlike');
    final index = _posts.indexWhere((post) => post.id == postId);
    if (index < 0) return;
    final post = _posts[index];
    if (post.likedByMe) {
      _posts[index] = post.copyWith(likedByMe: false, likes: post.likes - 1);
    }
  }

  @override
  Future<PageResponse<PostComment>> comments(
    int postId, {
    int page = 0,
    int size = FeedApi.commentsPageSize,
  }) async {
    commentCalls.add((postId: postId, page: page, size: size));
    await _enter('comments');
    _indexOfPost(postId);
    final all = _comments[postId] ?? const <PostComment>[];
    final start = page * size;
    final items = start >= all.length
        ? <PostComment>[]
        : all.sublist(start, math.min(start + size, all.length));
    return PageResponse(
      items: items,
      page: page,
      size: size,
      total: all.length,
    );
  }

  @override
  Future<PostComment> addComment(int postId, String text) async {
    await _enter('addComment');
    _indexOfPost(postId);
    addedComments.add((postId: postId, text: text));
    final comment = commentOf(
      _nextId++,
      postId: postId,
      authorId: myId,
      authorName: myName,
      body: text,
      createdAt: todayAt(12, 10),
    );
    (_comments[postId] ??= []).add(comment);
    _count(postId, 1);
    return comment;
  }

  @override
  Future<void> deleteComment(int commentId) async {
    await _enter('deleteComment');
    for (final entry in _comments.entries) {
      final index = entry.value.indexWhere((c) => c.id == commentId);
      if (index < 0) continue;
      final comment = entry.value[index];
      final post = _posts[_indexOfPost(entry.key)];
      if (comment.authorId != myId && post.authorId != myId) {
        throw const ApiException(
          message: 'Удалить комментарий может его автор или автор поста',
          statusCode: 403,
        );
      }
      deletedComments.add(commentId);
      entry.value.removeAt(index);
      _count(entry.key, -1);
      return;
    }
    throw const ApiException(message: 'Комментарий не найден', statusCode: 404);
  }

  @override
  Future<void> follow(int authorId) async {
    await _enter('follow');
    followedAuthors.add(authorId);
    followed.add(authorId);
    authors = authors.where((author) => author.id != authorId).toList();
  }

  @override
  Future<List<RecommendedAuthor>> recommendations({
    int limit = FeedApi.recommendationsLimit,
  }) async {
    recommendationCalls++;
    await _enter('recommendations');
    return authors.take(limit).toList();
  }
}
