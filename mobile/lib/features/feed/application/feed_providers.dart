import 'dart:async';
import 'dart:math' as math;

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/api/page_response.dart';
import '../../../core/auth/auth_notifier.dart';
import '../data/feed_api.dart';
import '../data/models/feed_post.dart';
import '../data/models/feed_scope.dart';
import 'paged_items.dart';

/// No automatic retry: the screen shows ErrorView with «Повторить» at once
/// (and pull-to-refresh does not hang while Riverpod retries in background).
Duration? _noRetry(int retryCount, Object error) => null;

/// Id of the signed-in student: whose posts and comments get a delete button.
final currentUserIdProvider = Provider.autoDispose<int?>(
  (ref) => ref.watch(authProvider.select((state) => state.user?.id)),
);

/// Which feed is shown. Lives as long as the screen is open; the campus feed
/// («Все») is the first thing a student sees.
class FeedScopeNotifier extends Notifier<FeedScope> {
  @override
  FeedScope build() => FeedScope.all;

  void select(FeedScope scope) => state = scope;
}

final feedScopeProvider =
    NotifierProvider.autoDispose<FeedScopeNotifier, FeedScope>(
      FeedScopeNotifier.new,
    );

/// The posts of one scope, newest first, and the commands on them. Likes,
/// deleting and the counter of comments change the list in place; only
/// publishing reads it again (see [FeedActions]).
class FeedNotifier extends PagedNotifier<FeedPost> {
  FeedNotifier(this.scope);

  final FeedScope scope;

  /// Posts whose like or unlike is on its way: another tap is ignored.
  final Set<int> _liking = {};

  @override
  int get pageSize => FeedApi.pageSize;

  @override
  Future<PageResponse<FeedPost>> fetchPage(int page, int size) =>
      ref.read(feedApiProvider).feed(scope: scope, page: page, size: size);

  /// Likes the post, or takes the like back. The heart and the number change
  /// at once; when the server refuses they are put back and the error is
  /// thrown for the screen to show.
  Future<void> toggleLike(int postId) async {
    final post = loaded?.items.where((p) => p.id == postId).firstOrNull;
    if (post == null || !_liking.add(postId)) return;
    final liked = !post.likedByMe;
    change((page) => page.mapItem(postId, (p) => _withLike(p, liked)));
    try {
      final api = ref.read(feedApiProvider);
      if (liked) {
        await api.like(postId);
      } else {
        await api.unlike(postId);
      }
    } catch (_) {
      // Put the heart back, unless the list was read again meanwhile.
      if (ref.mounted) {
        change(
          (page) => page.mapItem(
            postId,
            (p) => p.likedByMe == liked ? _withLike(p, !liked) : p,
          ),
        );
      }
      rethrow;
    } finally {
      _liking.remove(postId);
    }
  }

  static FeedPost _withLike(FeedPost post, bool liked) => post.copyWith(
    likedByMe: liked,
    likes: math.max(0, post.likes + (liked ? 1 : -1)),
  );

  /// Deletes the student's post and takes it off the list. A post that is
  /// gone already (404) counts as deleted; any other error is thrown.
  Future<void> deletePost(int postId) async {
    try {
      await ref.read(feedApiProvider).deletePost(postId);
    } on ApiException catch (error) {
      if (!error.isNotFound) rethrow;
    }
    if (!ref.mounted) return;
    final hadMore = loaded?.hasNext ?? false;
    change((page) => page.without(postId));
    if (hadMore) unawaited(reloadLoaded());
  }

  /// Shows [count] under the post: the comments panel knows the exact number.
  void setCommentCount(int postId, int count) => change(
    (page) => page.mapItem(
      postId,
      (p) => p.comments == count ? p : p.copyWith(comments: count),
    ),
  );
}

final feedProvider = AsyncNotifierProvider.autoDispose
    .family<FeedNotifier, PagedItems<FeedPost>, FeedScope>(
      FeedNotifier.new,
      retry: _noRetry,
    );

/// Commands that start the feed from the top again.
class FeedActions {
  const FeedActions(this._ref);

  final Ref _ref;

  /// Publishes a post. The feed is read again from its first page, where the
  /// new post is. Throws [ApiException] for the screen to show.
  Future<void> publish(String body) async {
    await _ref.read(feedApiProvider).publish(body);
    _ref.invalidate(feedProvider);
  }
}

final feedActionsProvider = Provider<FeedActions>(FeedActions.new);
