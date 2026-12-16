import 'dart:async';

import 'package:flutter_riverpod/flutter_riverpod.dart';

import '../../../core/api/api_exception.dart';
import '../../../core/api/page_response.dart';
import '../data/feed_api.dart';
import '../data/models/post_comment.dart';
import 'paged_items.dart';

/// No automatic retry: the panel shows its error with «Повторить» at once.
Duration? _noRetry(int retryCount, Object error) => null;

/// The comments under one post, the oldest first. Read only when the panel
/// is opened, and forgotten when it is closed.
class CommentsNotifier extends PagedNotifier<PostComment> {
  CommentsNotifier(this.postId);

  final int postId;

  @override
  int get pageSize => FeedApi.commentsPageSize;

  @override
  Future<PageResponse<PostComment>> fetchPage(int page, int size) =>
      ref.read(feedApiProvider).comments(postId, page: page, size: size);

  /// Writes a comment. Throws [ApiException] when the server refuses.
  ///
  /// The newest comment belongs at the very end of the list, so it is shown
  /// at once only when the list is loaded to its end; otherwise it is only
  /// counted and appears with the last page.
  Future<void> add(String text) async {
    final created = await ref.read(feedApiProvider).addComment(postId, text);
    if (!ref.mounted) return;
    change(
      (page) => page.hasNext
          ? page.copyWith(total: page.total + 1)
          : page.withAdded(created),
    );
  }

  /// Deletes a comment and takes it off the list. One that is gone already
  /// (404) counts as deleted; any other error is thrown.
  Future<void> remove(int commentId) async {
    try {
      await ref.read(feedApiProvider).deleteComment(commentId);
    } on ApiException catch (error) {
      if (!error.isNotFound) rethrow;
    }
    if (!ref.mounted) return;
    final hadMore = loaded?.hasNext ?? false;
    change((page) => page.without(commentId));
    if (hadMore) unawaited(reloadLoaded());
  }
}

final commentsProvider = AsyncNotifierProvider.autoDispose
    .family<CommentsNotifier, PagedItems<PostComment>, int>(
      CommentsNotifier.new,
      retry: _noRetry,
    );
